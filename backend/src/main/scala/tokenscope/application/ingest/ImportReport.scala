package tokenscope.application.ingest

import java.time.Instant
import tokenscope.domain.ingest.ImportTool

/** Per-tool counters of the import report (PRD FR-11). `filesScanned` counts the files actually
  * read; unchanged files are counted in `filesSkippedUnchanged` instead. Only numbers are reported:
  * no path or content from the user's sessions.
  */
final case class SourceReport(
    tool: ImportTool,
    available: Boolean,
    filesScanned: Long,
    filesSkippedUnchanged: Long,
    imported: Long,
    duplicates: Long,
    invalidLines: Long
)

final case class ImportReport(
    startedAt: Instant,
    finishedAt: Instant,
    sources: List[SourceReport],
    projectsCreated: Long,
    modelsCreated: Long
)

/** Whether a tool's session directory exists, for `GET /api/v1/imports/local/status`. */
final case class DetectedSource(tool: ImportTool, available: Boolean)
final case class ImportStatus(
    running: Boolean,
    lastReport: Option[ImportReport],
    sources: List[DetectedSource]
)
