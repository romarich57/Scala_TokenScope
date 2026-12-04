package tokenscope.domain.ingest

import zio.json.*
import LogMetadata.*

/** Reads one line of a Claude Code session log (`~/.claude/projects/<dir>/<session>.jsonl`).
  *
  * The decoders declare only the metadata fields: zio-json skips every other field, including the
  * message content, without keeping it. Unknown fields added by a new Claude Code version are
  * ignored the same way.
  */
object ClaudeCodeLogParser:
  private final case class Usage(
      @jsonField("input_tokens") input: Long,
      @jsonField("output_tokens") output: Long,
      @jsonField("cache_read_input_tokens") read: Option[Long],
      @jsonField("cache_creation_input_tokens") write: Option[Long]
  ) derives JsonDecoder

  private final case class Message(id: Option[String], model: Option[String], usage: Option[Usage])
      derives JsonDecoder
  private final case class Assistant(
      message: Option[Message],
      timestamp: Option[String],
      cwd: Option[String],
      requestId: Option[String],
      isApiErrorMessage: Option[Boolean]
  ) derives JsonDecoder
  private final case class MessageKind(model: Option[String]) derives JsonDecoder
  private final case class AssistantKind(message: Option[MessageKind]) derives JsonDecoder

  /** `Right(None)` for a line that is valid but carries no usage (user message, summary, synthetic
    * message), and `Left` for an invalid line, which the import counts and skips.
    */
  def parseLine(
      line: String,
      projectPathFallback: String
  ): Either[ParseError, Option[ImportedUsage]] =
    decode[EventType](line).flatMap {
      case EventType("assistant") =>
        decode[AssistantKind](line).flatMap { kind =>
          if kind.message.flatMap(_.model).contains("<synthetic>") then Right(None)
          else
            decode[Assistant](line).flatMap(event =>
              event.message.flatMap(message => message.usage.map(message -> _)) match
                case None                   => Right(None)
                case Some((message, usage)) =>
                  toUsage(event, message, usage, projectPathFallback).map(Some(_))
            )
        }
      case _ => Right(None)
    }

  private def toUsage(
      event: Assistant,
      message: Message,
      usage: Usage,
      fallback: String
  ): Either[ParseError, ImportedUsage] =
    for
      id <- required(message.id.filter(_.nonEmpty))
      identifier <- required(message.model).flatMap(model)
      project <- path(event.cwd.getOrElse(fallback))
      at <- required(event.timestamp).flatMap(timestamp)
      tokens <- TokenNormalizer.anthropic(
        usage.input,
        usage.output,
        usage.read.getOrElse(0L),
        usage.write.getOrElse(0L)
      )
    yield ImportedUsage(
      ImportTool.ClaudeCode,
      // Claude Code writes one line per content block of a response, all with the same message ID
      // and request ID: the shared key makes them count as one call.
      s"claude-code:$id:${event.requestId.getOrElse("")}",
      identifier,
      project,
      tokens,
      event.isApiErrorMessage.contains(true),
      at
    )
