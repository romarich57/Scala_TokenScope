package tokenscope.domain.ingest

import java.time.Instant
import tokenscope.domain.model.TokenUsage
import zio.test.*

object LogParsersSpec extends ZIOSpecDefault:
  private val at = "2026-12-03T10:00:00Z"
  private val context =
    """{"type":"turn_context","payload":{"model":"gpt-test","cwd":"/work/sample"}}"""

  private def codex(total: Long, input: Long, output: Long, extra: String = ""): String =
    s"""{"type":"event_msg","timestamp":"$at","payload":{"type":"token_count","info":{"total_token_usage":{"total_tokens":$total},"last_token_usage":{"input_tokens":$input,"output_tokens":$output$extra}}}}"""

  private val claude =
    s"""{"type":"assistant","timestamp":"$at","requestId":"req","message":{"id":"msg","model":"claude-test","usage":{"input_tokens":12,"output_tokens":7,"cache_read_input_tokens":9},"content":[{"text":"SECRET-PROMPT-CONTENT"}]}}"""

  def spec = suite("Import metadata parsers")(
    test("normalizes disjoint Anthropic counts and cached OpenAI inputs without adding reasoning") {
      assertTrue(
        TokenNormalizer.anthropic(12, 7, 9, 3) == Right(TokenUsage(12, 7, 9, 3)),
        TokenNormalizer.openAI(50, 20, 10, 3) == Right(TokenUsage(40, 20, 10, 3)),
        TokenNormalizer.openAI(5, 2, 8, 0) == Right(TokenUsage(0, 2, 8, 0)),
        TokenNormalizer.openAI(Long.MinValue, 2, Long.MaxValue, 0) == Left(
          ParseError.InvalidTokens
        ),
        TokenNormalizer.anthropic(Long.MaxValue, 1, 0, 0) == Left(ParseError.InvalidTokens),
        TokenNormalizer.anthropic(1, 1, -1, 0) == Left(ParseError.InvalidTokens)
      )
    },
    test("Claude retains metadata and uses its assigned project fallback when cwd is absent") {
      val result = ClaudeCodeLogParser.parseLine(claude, "/fallback")
      assertTrue(
        result == Right(
          Some(
            ImportedUsage(
              ImportTool.ClaudeCode,
              "claude-code:msg:req",
              "claude-test",
              "/fallback",
              TokenUsage(12, 7, 9, 0),
              false,
              Instant.parse(at)
            )
          )
        ),
        !result.toString.contains("SECRET-PROMPT-CONTENT")
      )
    },
    test(
      "Claude ignores non-assistant, missing-usage and synthetic messages and counts malformed input"
    ) {
      val inputs = List(
        """{"type":"user","message":{"usage":{"input_tokens":1}}}""",
        """{"type":"assistant","message":{"model":"claude-test"}}""",
        """{"type":"assistant","message":{"model":"<synthetic>","usage":"unused"}}"""
      )
      assertTrue(
        inputs.forall(line => ClaudeCodeLogParser.parseLine(line, "/fallback") == Right(None)),
        ClaudeCodeLogParser.parseLine("""{"type":"assistant","message":""", "/fallback") == Left(
          ParseError.InvalidJson
        ),
        ClaudeCodeLogParser.parseLine(
          claude.replace("\"input_tokens\":12", "\"input_tokens\":-1"),
          "/fallback"
        ) == Left(
          ParseError.InvalidTokens
        )
      )
    },
    test("Codex only accepts growth after a valid context and ignores repeated or null events") {
      val empty = CodexParseState()
      val first = codex(100, 90, 10, ""","cached_input_tokens":45,"reasoning_output_tokens":9""")
      val preContext = CodexLogParser.step(empty, first, "rollout-test")
      val (state, ignored) = CodexLogParser.step(empty, context, "rollout-test")
      val (advanced, accepted) = CodexLogParser.step(state, first, "rollout-test")
      val repeated = CodexLogParser.step(advanced, first, "rollout-test")
      val nullEvent = CodexLogParser.step(
        advanced,
        """{"type":"event_msg","payload":{"type":"token_count","info":null}}""",
        "rollout-test"
      )
      val invalid = CodexLogParser.step(advanced, codex(111, -3, 10), "rollout-test")
      val next = CodexLogParser.step(advanced, codex(111, 3, 8), "rollout-test")
      assertTrue(
        preContext == (empty, Left(ParseError.MissingContext)),
        ignored == Right(None),
        accepted == Right(
          Some(
            ImportedUsage(
              ImportTool.Codex,
              s"codex:rollout-test:$at:100",
              "gpt-test",
              "/work/sample",
              TokenUsage(45, 10, 45, 0),
              false,
              Instant.parse(at)
            )
          )
        ),
        repeated == (advanced, Right(None)),
        nullEvent == (advanced, Right(None)),
        invalid == (advanced, Left(ParseError.InvalidTokens)),
        next._1.lastTotal == 111,
        next._2.exists(_.isDefined)
      )
    }
  )
