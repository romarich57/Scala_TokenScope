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

/** One gate orders settings changes against writes. A successful disable waits for pending writes.
  */
final class TelemetryService private (
    settings: TelemetrySettingsRepository,
    requests: AIRequestRepository,
    projects: ProjectRepository,
    models: ModelRepository,
    providers: ProviderRepository,
    gate: Semaphore,
    changes: Hub[Unit],
    lastSeen: Ref[Map[RequestSource, Instant]],
    clients: Ref[Int]
):
  def status: IO[AppError, TelemetryStatus] =
    for
      enabled <- settings.enabled
      last <- lastSeen.get
    yield TelemetryStatus(
      enabled,
      last.get(RequestSource.ClaudeCode).map(_.toString),
      last.get(RequestSource.Codex).map(_.toString)
    )

  def setEnabled(value: Boolean): IO[AppError, Unit] = gate.withPermit(settings.setEnabled(value))

  def ingest(entries: List[TelemetryUsage]): IO[AppError, Int] = ingestBatch(entries).map(_.inserted)

  def ingestBatch(entries: List[TelemetryUsage]): IO[AppError, TelemetryBatchResult] = gate.withPermit {
    settings.enabled.flatMap { enabled =>
      if !enabled then ZIO.fail(AppError.Validation("telemetry", "Receiver disabled"))
      else ZIO.foreach(entries)(entry => insert(entry).map(Right(_)).catchSome {
        case _: AppError.ProjectNotFound | _: AppError.ProviderNotFound | _: AppError.Validation => ZIO.succeed(Left(()))
      }).map(results => TelemetryBatchResult(results.collect { case Right(count) => count }.sum, results.count(_.isLeft)))
    }
  }

  private def insert(entry: TelemetryUsage): IO[AppError, Int] =
    for
      _ <- projects.findById(entry.project).someOrFail(AppError.ProjectNotFound(entry.project))
      provider <- providers
        .findBySlug(entry.tool.providerSlug)
        .someOrFail(AppError.ProviderNotFound(entry.tool.providerSlug))
      now <- Clock.instant
      model <- models.findOrCreate(provider.id, entry.model, now).map(_.value)
      row = AIRequest(
        RequestId(DeterministicUuid.from(entry.identity)),
        entry.project,
        model.id,
        Some(entry.usage),
        model.pricing,
        CostCalculator.computeCost(Some(entry.usage), model.pricing),
        entry.latency,
        RequestStatus.Success,
        entry.tool.source,
        entry.occurredAt,
        now,
        now,
        1
      )
      inserted <- requests.insertAllIgnoringDuplicates(Chunk(row))
      _ <- lastSeen.update(_.updated(entry.tool.source, now))
      _ <- ZIO.when(inserted > 0)(changes.publish(()))
    yield inserted

  // Sliding fan-out bounds memory and avoids a slow browser blocking ingestion. Reconnect refetches REST.
  def events: ZStream[Any, Nothing, String] =
    ZStream
      .acquireReleaseWith(clients.modify(n => if n < 32 then (true, n + 1) else (false, n)))(
        accepted => ZIO.when(accepted)(clients.update(_ - 1)).unit
      )
      .flatMap { accepted =>
        if !accepted then ZStream.empty
        else
          ZStream.unwrapScoped {
            changes.subscribe.map { queue =>
              val updates = ZStream.fromQueue(queue).map(_ => "event: usage-changed\ndata: {}\n\n")
              val heartbeat = ZStream.repeatZIO(ZIO.sleep(15.seconds).as(": heartbeat\n\n"))
              ZStream.succeed("event: ready\ndata: {}\n\n") ++ updates.merge(heartbeat)
            }
          }
      }

object TelemetryService:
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
        changes <- Hub.sliding[Unit](64)
        last <- Ref.make(Map.empty[RequestSource, Instant])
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
