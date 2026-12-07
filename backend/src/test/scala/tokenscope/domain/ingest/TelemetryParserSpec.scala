package tokenscope.domain.ingest

import tokenscope.domain.model.TokenUsage
import zio.test.*

object TelemetryParserSpec extends ZIOSpecDefault:
  private def record(extra: String = "", input: Long = 10): String =
    s"""{"resourceLogs":[{"scopeLogs":[{"logRecords":[{"attributes":[
    {"key":"event.name","value":{"stringValue":"claude_code.api_request"}},
    {"key":"tokenscope.project_id","value":{"stringValue":"00000000-0000-0000-0000-000000000001"}},
    {"key":"session.id","value":{"stringValue":"session"}},
    {"key":"request_id","value":{"stringValue":"request"}},
    {"key":"model","value":{"stringValue":"claude-sonnet-4"}},
    {"key":"event.timestamp","value":{"stringValue":"2026-12-06T12:00:00Z"}},
    {"key":"input_tokens","value":{"intValue":"$input"}},
    {"key":"output_tokens","value":{"intValue":"5"}},
    {"key":"cache_read_tokens","value":{"intValue":"8"}}
    $extra]}]}]}]}"""

  def spec = suite("Telemetry metadata")(
    test("unknown cache creation is rejected rather than fabricated as zero") {
      assertTrue(TelemetryParser.parse(record()).exists(_.forall(_.isLeft)))
    },
    test("complete counters stay disjoint and native identity is deterministic") {
      val raw = record(",{\"key\":\"cache_creation_tokens\",\"value\":{\"intValue\":\"2\"}}")
      val result = TelemetryParser.parse(raw).toOption.toList.flatten.flatMap(_.toOption)
      assertTrue(
        result.size == 1,
        result.headOption.exists(_.usage.total == 25),
        result.headOption.exists(_.identity == "telemetry:CLAUDE_CODE:session:request")
      )
    },
    test("Codex excludes cached reads; unverified nonzero writes are rejected") {
      val complete =
        record(",{\"key\":\"cache_creation_tokens\",\"value\":{\"intValue\":\"0\"}}", 20)
          .replace("claude_code.api_request", "codex.sse_event")
          .replace("session.id", "conversation.id")
          .replace("input_tokens", "input_token_count")
          .replace("output_tokens", "output_token_count")
          .replace("cache_read_tokens", "cached_token_count")
          .replace("cache_creation_tokens", "cache_write_token_count")
          .replace(
            "\"attributes\":[",
            "\"attributes\":[{\"key\":\"event.kind\",\"value\":{\"stringValue\":\"response.completed\"}},"
          )
      val entries = TelemetryParser.parse(complete).toOption.toList.flatten.flatMap(_.toOption)
      val nonzeroWrite = complete.replace("\"intValue\":\"0\"", "\"intValue\":\"2\"")
      assertTrue(
        entries.headOption.exists(e => e.usage.inputTokens == 12 && e.usage.total == 25),
        TelemetryParser.parse(nonzeroWrite).exists(_.forall(_.isLeft))
      )
    },
    test(
      "observed Codex 0.167 export: the completion with counters is identified by its timestamp"
    ) {
      val stream = getClass.getResourceAsStream("/fixtures/codex/otel-0.167.0-alpha.3.2.json")
      val raw =
        try new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)
        finally stream.close()
      val rows = TelemetryParser.parse(raw).toOption.toList.flatten
      val accepted = rows.flatMap(_.toOption)
      assertTrue(
        rows.size == 2,
        rows.count(_.isLeft) == 1,
        accepted.map(_.identity) == List(
          "telemetry:CODEX:01a24d1a-df3d-70a2-9da1-6083ef49545d:at-2026-12-06T20:45:36.553Z"
        ),
        accepted.map(_.usage) == List(TokenUsage(80, 10, 20, 0)),
        accepted.forall(_.project.isEmpty)
      )
    },
    test("accepts the documented api_request event name, without or with an explicit project") {
      val complete = record(",{\"key\":\"cache_creation_tokens\",\"value\":{\"intValue\":\"2\"}}")
        .replace("claude_code.api_request", "api_request")
      val withoutProject = complete.replace(
        "{\"key\":\"tokenscope.project_id\",\"value\":{\"stringValue\":\"00000000-0000-0000-0000-000000000001\"}},",
        ""
      )
      val invalidProject = complete.replace("00000000-0000-0000-0000-000000000001", "not-a-uuid")
      def accepted(raw: String) =
        TelemetryParser.parse(raw).toOption.toList.flatten.flatMap(_.toOption)
      assertTrue(
        accepted(complete).flatMap(_.project).map(_.value.toString) ==
          List("00000000-0000-0000-0000-000000000001"),
        accepted(withoutProject).map(_.project) == List(None),
        accepted(invalidProject).isEmpty
      )
    },
    test("a call without a native ID keeps the same identity when it is delivered again") {
      val noNativeId = record(",{\"key\":\"cache_creation_tokens\",\"value\":{\"intValue\":\"2\"}}")
        .replace("{\"key\":\"request_id\",\"value\":{\"stringValue\":\"request\"}},", "")
      val identities =
        TelemetryParser
          .parse(noNativeId)
          .toOption
          .toList
          .flatten
          .flatMap(_.toOption)
          .map(_.identity)
      assertTrue(identities == List("telemetry:CLAUDE_CODE:session:at-2026-12-06T12:00:00Z"))
    },
    test("integer JSON intValue is accepted and fractional counters are refused") {
      val raw = record(",{\"key\":\"cache_creation_tokens\",\"value\":{\"intValue\":\"2\"}}")
      val number = raw.replace("\"intValue\":\"2\"", "\"intValue\":2")
      val fractional = raw.replace("\"intValue\":\"2\"", "\"intValue\":2.5")
      assertTrue(
        TelemetryParser.parse(number).exists(_.exists(_.isRight)),
        TelemetryParser.parse(fractional).exists(_.forall(_.isLeft))
      )
    },
    test("invalid JSON fails explicitly") {
      assertTrue(TelemetryParser.parse("invalid") == Left(ParseError.InvalidJson))
    },
    test("negative counters are rejected") {
      assertTrue(
        TelemetryParser
          .parse(record(",{\"key\":\"cache_creation_tokens\",\"value\":{\"intValue\":\"2\"}}", -1))
          .exists(_.forall(_.isLeft))
      )
    }
  )
