package tokenscope.domain.ingest

import java.time.Instant
import tokenscope.domain.model.{RequestSource, TokenUsage}

/** A tool whose local sessions can be imported, with the source and provider of its rows. */
enum ImportTool(val source: RequestSource, val providerSlug: String):
  case ClaudeCode extends ImportTool(RequestSource.ClaudeCode, "anthropic")
  case Codex extends ImportTool(RequestSource.Codex, "openai")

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
