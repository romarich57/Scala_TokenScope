package tokenscope.infrastructure.ingest

import java.io.IOException
import java.nio.file.{Files, LinkOption, NoSuchFileException, Path}
import java.nio.file.attribute.BasicFileAttributes
import scala.jdk.CollectionConverters.*
import scala.util.Using
import tokenscope.application.ingest.*
import tokenscope.domain.error.AppError
import tokenscope.domain.ingest.ImportTool
import tokenscope.infrastructure.config.ImportConfig
import zio.{IO, ZIO, URLayer, ZLayer}
import zio.stream.{Stream, ZPipeline, ZStream}

/** Reads session logs from `CLAUDE_HOME/projects` and `CODEX_HOME/sessions`.
  *
  * Privacy: only `*.jsonl` files (and, for Codex, `rollout-*.jsonl`) under those two directories
  * are opened, so authentication files such as `auth.json` are never read. Symbolic links are not
  * followed, so a link cannot redirect the import to another file.
  */
final class LocalSessionScanner(config: ImportConfig) extends SessionScanner:
  private val noLinks = LinkOption.NOFOLLOW_LINKS

  def available(tool: ImportTool): IO[AppError, Boolean] =
    blocking(sourceRoot(tool).isDefined)

  def scan(tool: ImportTool): IO[AppError, SourceFiles] =
    blocking {
      sourceRoot(tool) match
        case None       => SourceFiles(false, Nil)
        case Some(root) =>
          val files = Using.resource(Files.walk(root)) { paths =>
            paths
              .iterator()
              .asScala
              .filter(path => path != root && candidate(tool, path.getFileName.toString))
              .flatMap(path =>
                attributes(path).filter(_.isRegularFile).map { info =>
                  val relative = root.relativize(path)
                  // Fallback project when a Claude Code entry has no `cwd`: the directory that holds
                  // the session under `projects/`.
                  val project =
                    if relative.getNameCount > 1 then root.resolve(relative.getName(0)) else root
                  SessionFile(
                    path,
                    FileFingerprint(info.lastModifiedTime.toInstant, info.size),
                    project.toString
                  )
                }
              )
              .toList
          }
          SourceFiles(true, files)
    }

  def lines(file: SessionFile): Stream[AppError, String] =
    // Unlike fromPath, this open can refuse symlinks even if the entry changes after discovery.
    val input = ZIO.attemptBlockingIO {
      val parent = file.path.getParent
      if parent.toRealPath() != parent then throw IOException("Session directory has changed")
      Files.newInputStream(file.path, noLinks)
    }
    // Read only the bytes that existed at scan time, matching the recorded fingerprint. A line still
    // being written at that moment is cut, parsed as invalid, and read whole on the next import.
    (ZStream
      .fromInputStreamZIO(input)
      .take(file.fingerprint.size) >>> ZPipeline.utf8Decode >>> ZPipeline.splitLines)
      .mapError(_ => unavailable)

  private def sourceRoot(tool: ImportTool): Option[Path] =
    val home = tool match
      case ImportTool.ClaudeCode => config.claudeHome.resolve("projects")
      case ImportTool.Codex      => config.codexHome.resolve("sessions")
    attributes(home).filter(_.isDirectory).map(_ => home.toRealPath())

  private def attributes(path: Path): Option[BasicFileAttributes] =
    try Some(Files.readAttributes(path, classOf[BasicFileAttributes], noLinks))
    catch case _: NoSuchFileException => None

  private def candidate(tool: ImportTool, name: String): Boolean =
    name.endsWith(".jsonl") && (tool == ImportTool.ClaudeCode || name.startsWith("rollout-"))

  private def blocking[A](effect: => A): IO[AppError, A] =
    ZIO.attemptBlocking(effect).mapError(_ => unavailable)

  private val unavailable = AppError.StorageUnavailable("Could not read local session metadata")

object LocalSessionScanner:
  val layer: URLayer[ImportConfig, SessionScanner] =
    ZLayer.fromFunction(new LocalSessionScanner(_))
