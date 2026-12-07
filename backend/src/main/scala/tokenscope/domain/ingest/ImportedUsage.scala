package tokenscope.domain.ingest

import java.time.Instant
import tokenscope.domain.model.{RequestSource, TokenUsage}

/** A tool whose usage reaches TokenScope, with the provider and the source of its rows: `source`
  * for the local import of its session files, `telemetrySource` for its OTLP telemetry.
  */
enum ImportTool(
    val source: RequestSource,
    val telemetrySource: RequestSource,
    val providerSlug: String
):
  case ClaudeCode
      extends ImportTool(RequestSource.ClaudeCode, RequestSource.ClaudeTelemetry, "anthropic")
  case Codex extends ImportTool(RequestSource.Codex, RequestSource.CodexTelemetry, "openai")

  /** Stable tool name used in call identities; it must never change, or stored rows would be
    * inserted again.
    */
  def wire: String = source.wire

/** The metadata kept from one log line. It deliberately has no field for message content: prompts,
  * answers and tool output cannot reach the database or the logs (PRD FR-11).
  *
  * `dedupKey` identifies the API call; it becomes the row's UUID v5, so re-reading a log never
  * creates a duplicate.
  */
final case class ImportedUsage(
    tool: ImportTool,
    dedupKey: String,
    modelIdentifier: String,
    projectPath: String,
    usage: TokenUsage,
    isError: Boolean,
    occurredAt: Instant
)

/** Why a line was rejected. Fixed categories only: an error never carries text from the log. */
enum ParseError:
  case InvalidJson, InvalidMetadata, InvalidTokens, MissingContext
