package tokenscope.domain.ingest

import java.time.Instant
import tokenscope.domain.model.{RequestSource, TokenUsage}

enum ImportTool(val source: RequestSource, val providerSlug: String):
  case ClaudeCode extends ImportTool(RequestSource.ClaudeCode, "anthropic")
  case Codex extends ImportTool(RequestSource.Codex, "openai")

  def wire: String = source.wire

final case class ImportedUsage(
    tool: ImportTool,
    dedupKey: String,
    modelIdentifier: String,
    projectPath: String,
    usage: TokenUsage,
    isError: Boolean,
    occurredAt: Instant
)

enum ParseError:
  case InvalidJson, InvalidMetadata, InvalidTokens, MissingContext
