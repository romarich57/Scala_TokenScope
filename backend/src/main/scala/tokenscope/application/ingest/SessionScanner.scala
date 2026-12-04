package tokenscope.application.ingest

import java.nio.file.Path
import java.time.Instant
import tokenscope.domain.error.AppError
import tokenscope.domain.ingest.ImportTool
import zio.IO
import zio.stream.Stream

final case class FileFingerprint(lastModified: Instant, size: Long)
final case class SessionFile(path: Path, fingerprint: FileFingerprint, projectFallback: String)
final case class SourceFiles(available: Boolean, files: List[SessionFile])

trait SessionScanner:
  def available(tool: ImportTool): IO[AppError, Boolean]
  def scan(tool: ImportTool): IO[AppError, SourceFiles]
  def lines(file: SessionFile): Stream[AppError, String]
