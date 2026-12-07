package tokenscope.application.service

import java.time.Instant
import tokenscope.application.repository.*
import tokenscope.domain.error.AppError
import tokenscope.domain.ingest.TelemetryUsage
import tokenscope.domain.model.*
import tokenscope.domain.pricing.CostCalculator
import zio.*
import zio.stream.ZStream

final case class TelemetryBatchResult(inserted: Int, rejected: Int)

final case class TelemetryStatus(
    enabled: Boolean,
    lastClaude: Option[String],
    lastCodex: Option[String]
)

/** Reception of Claude Code and Codex telemetry into the account owning the telemetry token.
  *
  * Concurrency rules:
  *   - one `gate` permit orders setting changes against writes: once `setEnabled(user, false)`
  *     returns, no batch for that user is still being written, and later batches are refused;
  *   - each row's UUID v5 derives from the user and the call identity, and storage inserts it
  *     atomically or skips it: concurrent retransmissions of a record insert it once;
  *   - `changes` is a bounded sliding hub, so a slow browser never blocks ingestion; each
  *     subscriber only receives the notifications of its own user.
  */
final class TelemetryService private (
    settings: TelemetrySettingsRepository,
    requests: AIRequestRepository,
    projects: ProjectRepository,
    models: ModelRepository,
    providers: ProviderRepository,
    gate: Semaphore,
    changes: Hub[UserId],
    lastSeen: Ref[Map[(UserId, RequestSource), Instant]],
    clients: Ref[Int]
):
  import TelemetryService.*

  def status(userId: UserId): IO[AppError, TelemetryStatus] =
    for
      enabled <- settings.enabled(userId)
      last <- lastSeen.get
    yield TelemetryStatus(
      enabled,
      last.get((userId, RequestSource.ClaudeTelemetry)).map(_.toString),
      last.get((userId, RequestSource.CodexTelemetry)).map(_.toString)
    )

  def setEnabled(userId: UserId, value: Boolean): IO[AppError, Unit] =
    gate.withPermit(settings.setEnabled(userId, value))

  def ingest(userId: UserId, entries: List[TelemetryUsage]): IO[AppError, Int] =
    ingestBatch(userId, entries).map(_.inserted)

  /** Fails when the user has not enabled reception. Otherwise every entry is inserted or counted as
    * rejected (unknown project, missing provider, invalid data), so one bad record never blocks the
    * others of its batch.
    */
  def ingestBatch(
      userId: UserId,
      entries: List[TelemetryUsage]
  ): IO[AppError, TelemetryBatchResult] =
    gate.withPermit {
      settings.enabled(userId).flatMap { enabled =>
        if !enabled then ZIO.fail(AppError.Validation("telemetry", "Telemetry reception is off"))
        else
          ZIO
            .foreach(entries)(entry =>
              insert(userId, entry).map(Right(_)).catchSome {
                case _: AppError.ProjectNotFound | _: AppError.ProviderNotFound |
                    _: AppError.Validation =>
                  ZIO.succeed(Left(()))
              }
            )
            .map(results =>
              TelemetryBatchResult(
                results.collect { case Right(count) => count }.sum,
                results.count(_.isLeft)
              )
            )
      }
    }

  private def insert(userId: UserId, entry: TelemetryUsage): IO[AppError, Int] =
    for
      now <- Clock.instant
      project <- entry.project match
        case Some(id) => projects.findById(userId, id).someOrFail(AppError.ProjectNotFound(id))
        // Atomic lookup-or-insert, like the local import: concurrent batches share one project.
        case None =>
          projects
            .findOrCreateByPath(userId, defaultProjectPath, defaultProjectName, now)
            .map(_.value)
      provider <- providers
        .findBySlug(entry.tool.providerSlug)
        .someOrFail(AppError.ProviderNotFound(entry.tool.providerSlug))
      model <- models.findOrCreate(provider.id, entry.model, now).map(_.value)
      row = AIRequest(
        RequestId(DeterministicUuid.from(s"${userId.value}:${entry.identity}")),
        userId,
        project.id,
        model.id,
        Some(entry.usage),
        model.pricing,
        CostCalculator.computeCost(Some(entry.usage), model.pricing),
        entry.latency,
        RequestStatus.Success,
        entry.tool.telemetrySource,
        entry.occurredAt,
        now,
        now,
        1
      )
      inserted <- requests.insertAllIgnoringDuplicates(Chunk(row))
      _ <- lastSeen.update(_.updated((userId, entry.tool.telemetrySource), now))
      _ <- ZIO.when(inserted > 0)(changes.publish(userId))
    yield inserted

  /** Server-sent events for one user: `ready` on connection, `usage-changed` after an insertion for
    * that user, and a heartbeat comment. At most `maxClients` streams are open; an excess
    * connection ends at once. There is no replay: the browser reloads REST data on reconnection.
    */
  def events(userId: UserId): ZStream[Any, Nothing, String] =
    ZStream
      .acquireReleaseWith(
        clients.modify(n => if n < maxClients then (true, n + 1) else (false, n))
      )(accepted => ZIO.when(accepted)(clients.update(_ - 1)).unit)
      .flatMap { accepted =>
        if !accepted then ZStream.empty
        else
          ZStream.unwrapScoped {
            changes.subscribe.map { queue =>
              val updates = ZStream
                .fromQueue(queue)
                .filter(_ == userId)
                .as("event: usage-changed\ndata: {}\n\n")
              val heartbeat = ZStream.repeatZIO(ZIO.sleep(15.seconds).as(": heartbeat\n\n"))
              ZStream.succeed("event: ready\ndata: {}\n\n") ++ updates.merge(heartbeat)
            }
          }
      }

object TelemetryService:
  private val maxClients = 32

  /** Marker stored as the local path of each user's default telemetry project. */
  private[service] val defaultProjectPath = "telemetry:default"
  private val defaultProjectName = "Telemetry"

  val layer: URLayer[
    TelemetrySettingsRepository & AIRequestRepository & ProjectRepository & ModelRepository &
      ProviderRepository,
    TelemetryService
  ] =
    ZLayer.fromZIO {
      for
        settings <- ZIO.service[TelemetrySettingsRepository]
        requests <- ZIO.service[AIRequestRepository]
        projects <- ZIO.service[ProjectRepository]
        models <- ZIO.service[ModelRepository]
        providers <- ZIO.service[ProviderRepository]
        gate <- Semaphore.make(1)
        changes <- Hub.sliding[UserId](64)
        last <- Ref.make(Map.empty[(UserId, RequestSource), Instant])
        clients <- Ref.make(0)
      yield new TelemetryService(
        settings,
        requests,
        projects,
        models,
        providers,
        gate,
        changes,
        last,
        clients
      )
    }
