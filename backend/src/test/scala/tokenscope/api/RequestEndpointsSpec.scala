package tokenscope.api

import zio.http.*
import zio.json.ast.Json
import zio.test.*
import ApiTestSupport.*

object RequestEndpointsSpec extends ZIOSpecDefault:
  private val path = s"$prefix/requests"
  private val id = "39b51cec-e71a-4df7-8fa0-7ba0112dc987"
  private val timestamp = "2026-12-04T10:30:00Z"

  private def createBody(projectId: String): String =
    s"""{"id":"$id","projectId":"$projectId","provider":"anthropic","model":"claude-opus-5-5","inputTokens":1000,"outputTokens":500,"status":"SUCCESS","source":"EXTERNAL","occurredAt":"$timestamp"}"""

  private def updateBody(projectId: String): String =
    s"""{"projectId":"$projectId","provider":"anthropic","model":"claude-opus-5-5","inputTokens":1000,"outputTokens":250,"status":"ERROR","occurredAt":"$timestamp","expectedVersion":1}"""

  def spec = suite("Request HTTP endpoints")(
    test("creates, reads, filters, edits and deletes a real stored consumption") {
      seed {
        for
          projectId <- project("API Test")
          created <- call(path, Method.POST, createBody(projectId))
          found <- call(s"$path/$id")
          page <- call(s"$path?projectId=$projectId&source=EXTERNAL&limit=1")
          changed <- call(s"$path/$id", Method.PUT, updateBody(projectId))
          deleted <- call(s"$path/$id?expectedVersion=2", Method.DELETE)
          absent <- call(s"$path/$id")
        yield assertTrue(
          created.status == Status.Created,
          created.text("id").contains(id),
          created.text("costUsd").contains("0.014000000000"),
          created.text("pricing", "inputPricePerMillion").contains("4"),
          created.json("pricing", "cacheWritePricePerMillion").contains(Json.Str("8")),
          created.json("usage", "totalTokens").contains(Json.Num(1500)),
          created.json("usage", "cacheReadTokens").contains(Json.Num(0)),
          created.json("latencyMs").contains(Json.Null),
          found.status == Status.Ok,
          found.json() == created.json(),
          page.status == Status.Ok,
          page.json("pagination", "total").contains(Json.Num(1)),
          changed.status == Status.Ok,
          changed.json("version").contains(Json.Num(2)),
          changed.text("source").contains("EXTERNAL"),
          changed.text("costUsd").contains("0.009000000000"),
          deleted.status == Status.NoContent,
          deleted.body.isEmpty,
          absent.status == Status.NotFound,
          absent.error("REQUEST_NOT_FOUND")
        )
      }
    },
    test(
      "reports duplicate IDs, stale edits, missing versions and invalid parameters with the common error envelope"
    ) {
      seed {
        for
          projectId <- project("Conflict Test")
          _ <- call(path, Method.POST, createBody(projectId))
          duplicate <- call(path, Method.POST, createBody(projectId))
          _ <- call(s"$path/$id", Method.PUT, updateBody(projectId))
          stale <- call(s"$path/$id", Method.PUT, updateBody(projectId))
          noVersion <- call(s"$path/$id", Method.DELETE)
          invalidId <- call(s"$path/not-a-uuid")
          invalidPage <- call(s"$path?limit=101")
          repeated <- call(s"$path?limit=1&limit=2")
        yield assertTrue(
          duplicate.status == Status.Conflict,
          duplicate.error("DUPLICATE_REQUEST"),
          stale.status == Status.Conflict,
          stale.error("VERSION_CONFLICT"),
          stale.text("error", "details", "actual").contains("2"),
          noVersion.status == Status.BadRequest,
          noVersion.error("VALIDATION_ERROR", Some("expectedVersion")),
          invalidId.status == Status.BadRequest,
          invalidId.error("VALIDATION_ERROR", Some("id")),
          invalidPage.status == Status.BadRequest,
          invalidPage.error("VALIDATION_ERROR", Some("limit")),
          repeated.status == Status.BadRequest,
          repeated.error("VALIDATION_ERROR", Some("limit"))
        )
      }
    },
    test("rejects malformed JSON, external cost overrides and reserved import sources") {
      seed {
        for
          projectId <- project("Validation")
          malformed <- call(path, Method.POST, "{")
          overrideCost <- call(
            path,
            Method.POST,
            createBody(projectId).dropRight(1) + ""","costUsd":"0"}"""
          )
          reserved <- call(path, Method.POST, createBody(projectId).replace("EXTERNAL", "CODEX"))
          unknown <- call(
            path,
            Method.POST,
            createBody(projectId).replace("claude-opus-5-5", "not-catalogued")
          )
        yield assertTrue(
          malformed.status == Status.BadRequest,
          malformed.error("VALIDATION_ERROR", Some("body")),
          overrideCost.status == Status.BadRequest,
          overrideCost.error("VALIDATION_ERROR", Some("body")),
          reserved.status == Status.BadRequest,
          reserved.error("VALIDATION_ERROR", Some("source")),
          unknown.status == Status.NotFound,
          unknown.error("MODEL_NOT_FOUND")
        )
      }
    }
  )
