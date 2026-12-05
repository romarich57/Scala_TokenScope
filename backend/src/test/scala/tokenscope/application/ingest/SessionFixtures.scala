package tokenscope.application.ingest

import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.{Files, Path, StandardOpenOption}
import scala.jdk.CollectionConverters.*
import scala.util.Using
import tokenscope.infrastructure.config.ImportConfig
import zio.{Scope, Task, ZIO}

object SessionFixtures:
  final case class Home(root: Path):
    val config: ImportConfig = ImportConfig(root.resolve("claude"), root.resolve("codex"), None)
    val claudeSession: Path = config.claudeHome.resolve("projects/encoded-project/session-a.jsonl")
    val codexSession: Path = config.codexHome.resolve("sessions/2026/12/03/rollout-a.jsonl")

    def populate: Task[Unit] =
      ZIO.attemptBlocking {
        copyResource("claude-code/session-a.jsonl", claudeSession)
        copyResource("codex/rollout-a.jsonl", codexSession)
        val _ = Files.writeString(config.codexHome.resolve("auth.json"), "not session data", UTF_8)
        val _ = Files.writeString(
          codexSession.resolveSibling("unrelated.jsonl"),
          "not session data",
          UTF_8
        )
        val _ =
          Files.writeString(claudeSession.resolveSibling("auth.json"), "not session data", UTF_8)
        val _ = Files.createSymbolicLink(
          claudeSession.resolveSibling("linked.jsonl"),
          claudeSession.resolveSibling("auth.json")
        )
      }

    def completeClaudeLine: Task[Unit] =
      ZIO.attemptBlocking {
        val _ = Files.writeString(
          claudeSession,
          """{"id":"msg-3","model":"claude-test-unpriced","usage":{"input_tokens":1,"output_tokens":2}},"cwd":"/other/shared","timestamp":"2026-12-03T10:02:00Z"}""",
          UTF_8,
          StandardOpenOption.APPEND
        )
      }

  val scoped: ZIO[Scope, Throwable, Home] =
    ZIO
      .acquireRelease(
        ZIO.attemptBlocking(Files.createTempDirectory("tokenscope-import-").toRealPath())
      )(root =>
        ZIO.attemptBlocking {
          Using.resource(Files.walk(root))(
            _.iterator().asScala.toList.reverse.foreach(Files.delete)
          )
        }.orDie
      )
      .map(Home(_))

  private def copyResource(resource: String, destination: Path): Unit =
    val _ = Files.createDirectories(destination.getParent)
    val stream = Option(getClass.getResourceAsStream(s"/fixtures/$resource"))
      .getOrElse(throw IllegalStateException(s"Missing test fixture: $resource"))
    val _ = Using.resource(stream)(Files.copy(_, destination))
