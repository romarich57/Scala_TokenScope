package tokenscope.infrastructure.config

import java.nio.file.Path
import scala.util.Try
import zio.Duration

/** Local import settings: `CLAUDE_HOME`, `CODEX_HOME` and the optional `IMPORT_INTERVAL`. */
final case class ImportConfig(claudeHome: Path, codexHome: Path, interval: Option[Duration])

object ImportConfig:
  // A shorter period would mostly re-scan unchanged files.
  private val minimumSeconds = 30
  private val period = "([0-9]+)([smh])".r

  def defaults(homeDir: Path): ImportConfig =
    ImportConfig(homeDir.resolve(".claude"), homeDir.resolve(".codex"), None)

  def fromEnv(lookup: String => Option[String], homeDir: Path): Either[List[String], ImportConfig] =
    val default = defaults(homeDir)
    val claude = path(lookup, "CLAUDE_HOME", default.claudeHome)
    val codex = path(lookup, "CODEX_HOME", default.codexHome)
    val interval = lookup("IMPORT_INTERVAL")
      .map(_.trim)
      .filter(_.nonEmpty)
      .fold(Right(None): Either[String, Option[Duration]]) { raw =>
        val duration = raw match
          case period(count, unit) =>
            val multiplier = unit match
              case "s" => 1L
              case "m" => 60L
              case _   => 3600L
            count.toLongOption
              .filter(n => n <= Long.MaxValue / multiplier)
              .map(_ * multiplier)
              .filter(_ >= minimumSeconds)
              .flatMap(seconds => Try(Duration.fromSeconds(seconds)).toOption)
          case _ => None
        duration.map(Some(_)).toRight("IMPORT_INTERVAL must be at least 30s (formats: 30s, 5m, 1h)")
      }
    (claude, codex, interval) match
      case (Right(c), Right(x), Right(i)) => Right(ImportConfig(c, x, i))
      case _                              =>
        Left(claude.left.toSeq.toList ++ codex.left.toSeq.toList ++ interval.left.toSeq.toList)

  private def path(
      lookup: String => Option[String],
      key: String,
      default: Path
  ): Either[String, Path] =
    lookup(key)
      .map(_.trim)
      .filter(_.nonEmpty)
      .fold(Right(default): Either[String, Path])(value =>
        Try(Path.of(value)).toEither.left.map(_ => s"$key must be a valid path")
      )
