package tokenscope.application.service

import java.nio.file.Path
import java.time.Instant
import tokenscope.application.ingest.*
import tokenscope.application.repository.*
import tokenscope.domain.error.AppError
import tokenscope.domain.ingest.*
import tokenscope.domain.model.ProviderId
import zio.*

final class ImportService private (
    scanner: SessionScanner,
    providers: ProviderRepository,
    batch: ImportBatch,
    gate: Semaphore,
    fingerprints: Ref[Map[Path, FileFingerprint]],
    lastReport: Ref[Option[ImportReport]]
):
  private val fileParallelism = 4
  private val batchSize = 500
  private val tools = ImportTool.values.toList

  def runOnce: IO[AppError, ImportReport] =
    gate.tryWithPermit(run).someOrFail(AppError.ImportAlreadyRunning)

  def status: IO[AppError, ImportStatus] =
    for
      sources <- ZIO.foreach(tools)(tool => scanner.available(tool).map(DetectedSource(tool, _)))
      available <- gate.available
      report <- lastReport.get
    yield ImportStatus(available == 0, report, sources)

  def runPeriodically(interval: Duration): ZIO[Scope, Nothing, Unit] =
    runOnce
      .catchAllCause { cause =>
        if cause.isInterruptedOnly then ZIO.interrupt
        else ZIO.logWarning("Local session import failed; it will be retried on the next interval")
      }
      .repeat(Schedule.spaced(interval))
      .forkScoped
      .unit

  private def run: IO[AppError, ImportReport] =
    for
      started <- Clock.instant
      previous <- fingerprints.get
      sources <- ZIO.foreach(tools)(tool => scanner.scan(tool).map(tool -> _))
      work = sources.flatMap((tool, source) => source.files.map(tool -> _))
      outcomes <- ZIO
        .foreachPar(work) { (tool, file) =>
          if previous.get(file.path).contains(file.fingerprint) then
            ZIO.succeed((tool, true, ImportCounts()))
          else importFile(tool, file, started).map(counts => (tool, false, counts))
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
      _ <- lastReport.set(Some(report))
    yield report

  private def importFile(
      tool: ImportTool,
      file: SessionFile,
      now: Instant
  ): IO[AppError, ImportCounts] =
    val sessionId = file.path.getFileName.toString.stripSuffix(".jsonl")
    val parsed = scanner.lines(file).mapAccum(CodexParseState()) { (state, line) =>
      tool match
        case ImportTool.ClaudeCode =>
          (state, ClaudeCodeLogParser.parseLine(line, file.projectFallback))
        case ImportTool.Codex => CodexLogParser.step(state, line, sessionId)
    }
    val counts = parsed.grouped(batchSize).runFoldZIO(ImportCounts()) { (totals, group) =>
      val entries = group.collect { case Right(Some(entry)) => entry }
      val invalid = group.count(_.isLeft).toLong
      if entries.isEmpty then ZIO.succeed(totals + ImportCounts(invalidLines = invalid))
      else
        providerId(tool)
          .flatMap(batch.persist(entries, _, now))
          .map(next => totals + next + ImportCounts(invalidLines = invalid))
    }
    // A failed or interrupted file remains eligible for retry; committed batches are idempotent.
    counts.tap(_ => fingerprints.update(_.updated(file.path, file.fingerprint)))

  private def providerId(tool: ImportTool): IO[AppError, ProviderId] =
    providers
      .findBySlug(tool.providerSlug)
      .map(_.map(_.id))
      .someOrFail(AppError.ProviderNotFound(tool.providerSlug))

object ImportService:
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
        fingerprints <- Ref.make(Map.empty[Path, FileFingerprint])
        last <- Ref.make(Option.empty[ImportReport])
      yield new ImportService(
        scanner,
        providers,
        new ImportBatch(projects, models, requests),
        gate,
        fingerprints,
        last
      )
    }
