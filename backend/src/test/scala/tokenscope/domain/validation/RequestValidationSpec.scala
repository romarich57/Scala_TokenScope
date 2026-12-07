package tokenscope.domain.validation

import tokenscope.domain.RequestViewFixtures.*
import tokenscope.domain.error.AppError.Validation
import tokenscope.domain.model.*
import zio.test.*

object RequestValidationSpec extends ZIOSpecDefault:
  private val input = CreateRequestInput(
    projectId.value.toString,
    "SUCCESS",
    "EXTERNAL",
    date.toString,
    modelId = Some(modelId.value.toString),
    inputTokens = Some(1200L),
    outputTokens = Some(350L)
  )

  private def errorField(result: Either[Validation, Any]): Either[String, Any] =
    result.left.map(_.field)

  def spec = suite("RequestValidation")(
    test(
      "validates a UUID model reference and defaults omitted cache counters only for known usage"
    ) {
      val request = RequestValidation.create(input)
      assertTrue(
        request == Right(
          ValidCreateRequest(
            None,
            RequestSource.External,
            RequestData(
              projectId,
              ModelRef.ById(modelId),
              Some(TokenUsage(1200, 350, 0, 0)),
              None,
              RequestStatus.Success,
              date
            )
          )
        )
      )
    },
    test("accepts a provider/model reference, a client UUID and completely unknown usage") {
      val requestId = RequestId(DeterministicUuid.from("client"))
      val request = RequestValidation.create(
        input.copy(
          id = Some(requestId.value.toString),
          modelId = None,
          provider = Some("anthropic"),
          model = Some("test-model"),
          inputTokens = None,
          outputTokens = None,
          status = "ERROR",
          latencyMs = Some(0L)
        )
      )
      assertTrue(
        request == Right(
          ValidCreateRequest(
            Some(requestId),
            RequestSource.External,
            RequestData(
              projectId,
              ModelRef.ByIdentifier("anthropic", "test-model"),
              None,
              Some(0L),
              RequestStatus.Error,
              date
            )
          )
        )
      )
    },
    test("rejects negative values and a sum that would overflow") {
      assertTrue(
        errorField(RequestValidation.create(input.copy(inputTokens = Some(-1L)))) == Left(
          "inputTokens"
        ),
        errorField(RequestValidation.create(input.copy(outputTokens = Some(-1L)))) == Left(
          "outputTokens"
        ),
        errorField(RequestValidation.create(input.copy(cacheReadTokens = Some(-1L)))) == Left(
          "cacheReadTokens"
        ),
        errorField(RequestValidation.create(input.copy(cacheWriteTokens = Some(-1L)))) == Left(
          "cacheWriteTokens"
        ),
        errorField(RequestValidation.create(input.copy(latencyMs = Some(-1L)))) == Left(
          "latencyMs"
        ),
        errorField(RequestValidation.create(input.copy(inputTokens = Some(Long.MaxValue)))) == Left(
          "outputTokens"
        )
      )
    },
    test("rejects incomplete usage and cache counters without base usage, even when zero") {
      assertTrue(
        errorField(RequestValidation.create(input.copy(inputTokens = None))) == Left("inputTokens"),
        errorField(RequestValidation.create(input.copy(outputTokens = None))) == Left(
          "outputTokens"
        ),
        errorField(
          RequestValidation.create(
            input.copy(inputTokens = None, outputTokens = None, cacheReadTokens = Some(0L))
          )
        ) == Left("cacheReadTokens"),
        errorField(
          RequestValidation.create(
            input.copy(inputTokens = None, outputTokens = None, cacheWriteTokens = Some(0L))
          )
        ) == Left("cacheWriteTokens")
      )
    },
    test("requires exactly one complete model reference") {
      assertTrue(
        errorField(
          RequestValidation.create(
            input.copy(provider = Some("anthropic"), model = Some("test-model"))
          )
        ) == Left("modelId"),
        errorField(RequestValidation.create(input.copy(modelId = None))) == Left("modelId"),
        errorField(
          RequestValidation.create(input.copy(modelId = None, provider = Some("anthropic")))
        ) == Left("model"),
        errorField(
          RequestValidation.create(input.copy(modelId = None, model = Some("test-model")))
        ) == Left("provider")
      )
    },
    test("rejects invalid UUIDs, timestamps, status and source with the JSON field in the error") {
      assertTrue(
        errorField(RequestValidation.create(input.copy(projectId = "bad-id"))) == Left("projectId"),
        errorField(RequestValidation.create(input.copy(id = Some("bad-id")))) == Left("id"),
        errorField(RequestValidation.create(input.copy(modelId = Some("bad-id")))) == Left(
          "modelId"
        ),
        errorField(RequestValidation.create(input.copy(occurredAt = "2026-12-04"))) == Left(
          "occurredAt"
        ),
        errorField(RequestValidation.create(input.copy(status = "success"))) == Left("status"),
        errorField(RequestValidation.create(input.copy(source = "OTHER"))) == Left("source"),
        errorField(RequestValidation.create(input.copy(source = "CLAUDE_CODE"))) == Left("source"),
        errorField(RequestValidation.create(input.copy(source = "CODEX"))) == Left("source"),
        errorField(RequestValidation.create(input.copy(source = "CLAUDE_TELEMETRY"))) == Left(
          "source"
        ),
        errorField(RequestValidation.create(input.copy(source = "CODEX_TELEMETRY"))) == Left(
          "source"
        )
      )
    },
    test("updates validate the version and the same mutable fields as creation") {
      val update =
        UpdateRequestInput(input.projectId, "ERROR", input.occurredAt, "1", modelId = input.modelId)
      assertTrue(
        RequestValidation.update(update).map(_.expectedVersion) == Right(1L),
        errorField(RequestValidation.update(update.copy(expectedVersion = "0"))) == Left(
          "expectedVersion"
        ),
        errorField(RequestValidation.update(update.copy(latencyMs = Some(-1L)))) == Left(
          "latencyMs"
        )
      )
    }
  )
