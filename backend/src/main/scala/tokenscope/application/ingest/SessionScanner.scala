package tokenscope.application.ingest

import java.nio.file.Path
import java.time.Instant
import tokenscope.domain.error.AppError
import tokenscope.domain.ingest.ImportTool
import zio.IO
import zio.stream.Stream

/** Modification time and size of a session file. An unchanged fingerprint means the file was
  * already imported and can be skipped.
  */
final case class FileFingerprint(lastModified: Instant, size: Long)
final case class SessionFile(path: Path, fingerprint: FileFingerprint, projectFallback: String)
final case class SourceFiles(available: Boolean, files: List[SessionFile])

/** Access to the local session logs, implemented with the file system in `infrastructure`. */
trait SessionScanner:
  def available(tool: ImportTool): IO[AppError, Boolean]

  /** Lists the tool's session files. A missing directory is an unavailable source, not an error. */
  def scan(tool: ImportTool): IO[AppError, SourceFiles]

  /** Streams the lines of a file, up to the size recorded by `scan`. */
  def lines(file: SessionFile): Stream[AppError, String]
