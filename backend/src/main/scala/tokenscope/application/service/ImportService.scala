package tokenscope.application.service

import java.nio.file.Path
import java.time.Instant
import tokenscope.application.ingest.*
import tokenscope.application.repository.*
import tokenscope.domain.error.AppError
import tokenscope.domain.ingest.*
import tokenscope.domain.model.{ProviderId, UserId}
import zio.*

/** Import of local Claude Code and Codex sessions (PRD FR-11).
  *
  * Concurrency rules:
  *   - one import at a time: the `gate` semaphore has one permit, and `tryWithPermit` refuses a
  *     second import immediately (409) instead of queueing it behind the running one;
  *   - inside an import, up to four files are read in parallel;
  *   - `fingerprints` and `lastReport` are `Ref`s, so the status endpoint can read them while an
  *     import runs.
  *
  * The import reads the session files of the machine running the backend and stores them in the
  * account of the user who starts it. Fingerprints and reports are kept per user, so a file already
  * imported by one user is still imported for another.
  */
final class ImportService private (
    scanner: SessionScanner,
    providers: ProviderRepository,
    batch: ImportBatch,
    gate: Semaphore,
    fingerprints: Ref[Map[(UserId, Path), FileFingerprint]],
    lastReport: Ref[Map[UserId, ImportReport]]
):
  private val fileParallelism = 4
  private val batchSize = 500
  private val tools = ImportTool.values.toList

  /** Runs one import, or fails with `ImportAlreadyRunning` if another one holds the permit. */
  def runOnce(userId: UserId): IO[AppError, ImportReport] =
    gate.tryWithPermit(run(userId)).someOrFail(AppError.ImportAlreadyRunning)

  def status(userId: UserId): IO[AppError, ImportStatus] =
    for
      sources <- ZIO.foreach(tools)(tool => scanner.available(tool).map(DetectedSource(tool, _)))
      available <- gate.available
      report <- lastReport.get.map(_.get(userId))
    yield ImportStatus(available == 0, report, sources)

  /** Runs an import now, then `interval` after the end of each attempt. The fiber belongs to the
    * caller's scope, so it stops with the server. A failure is logged and never ends the loop.
    */
  def runPeriodically(userId: UserId, interval: Duration): ZIO[Scope, Nothing, Unit] =
    runOnce(userId)
      .catchAllCause(ImportService.logPeriodicFailure)
      .repeat(Schedule.spaced(interval))
      .forkScoped
      .unit

  private def run(userId: UserId): IO[AppError, ImportReport] =
    for
      started <- Clock.instant
      // Files whose size and modification time match the previous import are skipped. This state is
      // in memory only: after a restart every file is read again, and the UUIDs prevent duplicates.
      previous <- fingerprints.get
      sources <- ZIO.foreach(tools)(tool => scanner.scan(tool).map(tool -> _))
      work = sources.flatMap((tool, source) => source.files.map(tool -> _))
      outcomes <- ZIO
        .foreachPar(work) { (tool, file) =>
          if previous.get((userId, file.path)).contains(file.fingerprint) then
            ZIO.succeed((tool, true, ImportCounts()))
          else importFile(userId, tool, file, started).map(counts => (tool, false, counts))
        }
        .withParallelism(fileParallelism)
      reports = sources.map { (tool, source) =>
        val matching = outcomes.collect {
          case (owner, skipped, counts) if owner == tool => (skipped, counts)
        }
        val sum = matching.iterator.map(_._2).foldLeft(ImportCounts())(_ + _)
        SourceReport(
          tool,
          source.available,
          matching.count(!_._1).toLong,
          matching.count(_._1).toLong,
          sum.imported,
          sum.duplicates,
          sum.invalidLines
        )
      }
      total = outcomes.iterator.map(_._3).foldLeft(ImportCounts())(_ + _)
      finished <- Clock.instant
      report = ImportReport(started, finished, reports, total.projectsCreated, total.modelsCreated)
      _ <- lastReport.update(_.updated(userId, report))
    yield report

  private def importFile(
      userId: UserId,
      tool: ImportTool,
      file: SessionFile,
      now: Instant
  ): IO[AppError, ImportCounts] =
    val sessionId = file.path.getFileName.toString.stripSuffix(".jsonl")
    // `either` turns a read failure into a last element: it ends this file only, instead of failing
    // the whole import. Storage errors from `persist` still fail the import.
    val parsed = scanner.lines(file).either.mapAccum(CodexParseState()) {
      case (state, Left(unreadable)) => (state, Left(unreadable))
      case (state, Right(line))      =>
        tool match
          case ImportTool.ClaudeCode =>
            (state, Right(ClaudeCodeLogParser.parseLine(line, file.projectFallback)))
          case ImportTool.Codex =>
            // The Codex parser threads the current model and cumulative total through the file.
            val (next, result) = CodexLogParser.step(state, line, sessionId)
            (next, Right(result))
    }
    val outcome = parsed.grouped(batchSize).runFoldZIO((ImportCounts(), true)) {
      case ((totals, readable), group) =>
        val results = group.collect { case Right(result) => result }
        val entries = results.collect { case Right(Some(entry)) => entry }
        val invalid = ImportCounts(invalidLines = results.count(_.isLeft).toLong)
        val stillReadable = readable && group.forall(_.isRight)
        if entries.isEmpty then ZIO.succeed((totals + invalid, stillReadable))
        else
          providerId(tool)
            .flatMap(batch.persist(userId, entries, _, now))
            .map(next => (totals + next + invalid, stillReadable))
    }
    outcome.flatMap { (counts, readable) =>
      // The fingerprint is recorded only after every batch of a fully read file is committed. A
      // failed, unreadable or interrupted file is read again next time; its committed rows are then
      // counted as duplicates thanks to their deterministic IDs.
      if readable then
        fingerprints.update(_.updated((userId, file.path), file.fingerprint)).as(counts)
      else
        // No path in the log: it would reveal the user's directory names.
        ZIO
          .logWarning("A local session file could not be read; it will be read on the next import")
          .as(counts)
    }

  private def providerId(tool: ImportTool): IO[AppError, ProviderId] =
    providers
      .findBySlug(tool.providerSlug)
      .map(_.map(_.id))
      .someOrFail(AppError.ProviderNotFound(tool.providerSlug))

object ImportService:
  /** A periodic run that finds a manual import in progress is skipped, not failed. */
  private[application] def logPeriodicFailure(cause: Cause[AppError]): UIO[Unit] =
    if cause.isInterruptedOnly then ZIO.interrupt
    else if cause.failureOption.contains(AppError.ImportAlreadyRunning) then
      ZIO.logInfo("Periodic local session import skipped: another import is running")
    else ZIO.logWarning("Local session import failed; it will be retried on the next interval")

  val layer: URLayer[
    SessionScanner & ProviderRepository & ProjectRepository & ModelRepository & AIRequestRepository,
    ImportService
  ] =
    ZLayer.fromZIO {
      for
        scanner <- ZIO.service[SessionScanner]
        providers <- ZIO.service[ProviderRepository]
        projects <- ZIO.service[ProjectRepository]
        models <- ZIO.service[ModelRepository]
        requests <- ZIO.service[AIRequestRepository]
        gate <- Semaphore.make(1)
        fingerprints <- Ref.make(Map.empty[(UserId, Path), FileFingerprint])
        last <- Ref.make(Map.empty[UserId, ImportReport])
      yield new ImportService(
        scanner,
        providers,
        new ImportBatch(projects, models, requests),
        gate,
        fingerprints,
        last
      )
    }
