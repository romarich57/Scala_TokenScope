package tokenscope.domain.ingest

import java.time.Instant
import scala.util.Try
import tokenscope.domain.model.{ProjectId, TokenUsage}
import zio.json.*

/** One model call reported by telemetry. `project` is the optional `tokenscope.project_id`
  * attribute; without it the receiver uses the user's default telemetry project.
  */
final case class TelemetryUsage(
    tool: ImportTool,
    identity: String,
    project: Option[ProjectId],
    model: String,
    usage: TokenUsage,
    occurredAt: Instant,
    latency: Option[Long]
)

/** Decodes only an OTLP/JSON metadata envelope; message bodies are never decoded. Pure: the same
  * records always give the same usages and identities.
  */
object TelemetryParser:
  private final case class Value(stringValue: Option[String], intValue: Option[zio.json.ast.Json])
      derives JsonDecoder
  private final case class Attribute(key: String, value: Value) derives JsonDecoder
  private final case class Resource(attributes: List[Attribute] = Nil) derives JsonDecoder
  private final case class Record(timeUnixNano: Option[String], attributes: List[Attribute] = Nil)
      derives JsonDecoder
  private final case class Scope(logRecords: List[Record] = Nil) derives JsonDecoder
  private final case class Logs(resource: Option[Resource], scopeLogs: List[Scope] = Nil)
      derives JsonDecoder
  private final case class Envelope(resourceLogs: List[Logs]) derives JsonDecoder

  def parse(raw: String): Either[ParseError, List[Either[ParseError, TelemetryUsage]]] =
    raw.fromJson[Envelope].left.map(_ => ParseError.InvalidJson).map { envelope =>
      envelope.resourceLogs.flatMap { logs =>
        val resource = values(logs.resource.toList.flatMap(_.attributes))
        logs.scopeLogs.flatMap(_.logRecords).map { record =>
          normalize(resource ++ values(record.attributes), record.timeUnixNano)
        }
      }
    }

  private def values(attributes: List[Attribute]): Map[String, String] =
    attributes
      .flatMap(a =>
        a.value.stringValue
          .orElse(a.value.intValue.flatMap {
            case zio.json.ast.Json.Str(value) => Some(value)
            case zio.json.ast.Json.Num(value) => Try(value.toBigIntegerExact.toString).toOption
            case _                            => None
          })
          .map(a.key -> _)
      )
      .toMap

  private def normalize(
      fields: Map[String, String],
      nanoTime: Option[String]
  ): Either[ParseError, TelemetryUsage] =
    def required(key: String): Either[ParseError, String] =
      fields.get(key).filter(_.nonEmpty).toRight(ParseError.MissingContext)
    def count(key: String): Either[ParseError, Long] =
      required(key).flatMap(_.toLongOption.toRight(ParseError.InvalidTokens))
    for
      event <- required("event.name")
      tool <- event match
        // Claude Code documents the event as `claude_code.api_request` but sets the `event.name`
        // attribute to `api_request`; both spellings are accepted.
        case "api_request" | "claude_code.api_request" => Right(ImportTool.ClaudeCode)
        case "codex.sse_event" if fields.get("event.kind").contains("response.completed") =>
          Right(ImportTool.Codex)
        case _ => Left(ParseError.InvalidMetadata)
      // A project is never guessed from a repository name: either an explicit UUID or none.
      project <- fields.get("tokenscope.project_id").filter(_.nonEmpty) match
        case None        => Right(None)
        case Some(value) =>
          ProjectId.fromString(value).map(Some(_)).toRight(ParseError.InvalidMetadata)
      model <- required("model").flatMap(LogMetadata.model)
      session <- required(if tool == ImportTool.ClaudeCode then "session.id" else "conversation.id")
      // The identity must be identical when the same record is delivered again. A native request ID
      // is preferred; Codex 0.167 sends none, so the event timestamp, which a retransmission keeps,
      // identifies the call within its session instead.
      native <- fields
        .get("request_id")
        .orElse(fields.get("response_id"))
        .orElse(fields.get("client_request_id"))
        .orElse(fields.get("event.timestamp").map(at => s"at-$at"))
        .filter(_.nonEmpty)
        .toRight(ParseError.MissingContext)
      _ <- Either.cond(
        session.matches("[A-Za-z0-9._-]{1,256}") && native.matches("[A-Za-z0-9._:-]{1,256}"),
        (),
        ParseError.InvalidMetadata
      )
      at <- fields.get("event.timestamp") match
        case Some(value) =>
          Try(Instant.parse(value)).toEither.left.map(_ => ParseError.InvalidMetadata)
        case None =>
          nanoTime
            .flatMap(value => Try(BigInt(value)).toOption)
            .filter(_ > 0)
            .flatMap(n =>
              Try(
                Instant.ofEpochSecond(
                  (n / 1000000000L).bigInteger.longValueExact(),
                  (n % 1000000000L).toLong
                )
              ).toOption
            )
            .toRight(ParseError.InvalidMetadata)
      input <- count(if tool == ImportTool.ClaudeCode then "input_tokens" else "input_token_count")
      output <- count(
        if tool == ImportTool.ClaudeCode then "output_tokens" else "output_token_count"
      )
      read <- count(
        if tool == ImportTool.ClaudeCode then "cache_read_tokens" else "cached_token_count"
      )
      write <- count(
        if tool == ImportTool.ClaudeCode then "cache_creation_tokens" else "cache_write_token_count"
      )
      usage <-
        if tool == ImportTool.ClaudeCode then TokenNormalizer.anthropic(input, output, read, write)
        // Codex 0.167 confirms cached reads are part of input. The inclusion semantics of
        // nonzero writes are not established for that exporter: refuse instead of guessing.
        else if write != 0 || read > input then Left(ParseError.InvalidTokens)
        else TokenNormalizer.openAI(input, output, read, write)
      latency <- fields.get("duration_ms") match
        case None        => Right(None)
        case Some(value) =>
          value.toLongOption.filter(_ >= 0).map(Some(_)).toRight(ParseError.InvalidMetadata)
    yield TelemetryUsage(
      tool,
      s"telemetry:${tool.wire}:$session:$native",
      project,
      model,
      usage,
      at,
      latency
    )
