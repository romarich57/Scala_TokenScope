package tokenscope.api.dto

import tokenscope.application.ingest.{DetectedSource, ImportReport, ImportStatus, SourceReport}
import zio.schema.{Schema, derived}

final case class ImportSourceResponse(
    tool: String,
    available: Boolean,
    filesScanned: Long,
    filesSkippedUnchanged: Long,
    imported: Long,
    duplicates: Long,
    invalidLines: Long
) derives Schema

object ImportSourceResponse:
  def from(source: SourceReport): ImportSourceResponse =
    ImportSourceResponse(
      source.tool.wire,
      source.available,
      source.filesScanned,
      source.filesSkippedUnchanged,
      source.imported,
      source.duplicates,
      source.invalidLines
    )

final case class ImportResponse(
    startedAt: String,
    finishedAt: String,
    sources: List[ImportSourceResponse],
    projectsCreated: Long,
    modelsCreated: Long
) derives Schema

object ImportResponse:
  def from(report: ImportReport): ImportResponse =
    ImportResponse(
      report.startedAt.toString,
      report.finishedAt.toString,
      report.sources.map(ImportSourceResponse.from),
      report.projectsCreated,
      report.modelsCreated
    )

final case class DetectedSourceResponse(tool: String, available: Boolean) derives Schema

object DetectedSourceResponse:
  def from(source: DetectedSource): DetectedSourceResponse =
    DetectedSourceResponse(source.tool.wire, source.available)

final case class ImportStatusResponse(
    running: Boolean,
    lastReport: Option[ImportResponse],
    sources: List[DetectedSourceResponse]
) derives Schema

object ImportStatusResponse:
  def from(status: ImportStatus): ImportStatusResponse =
    ImportStatusResponse(
      status.running,
      status.lastReport.map(ImportResponse.from),
      status.sources.map(DetectedSourceResponse.from)
    )
