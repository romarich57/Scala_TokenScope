package tokenscope.api

import zio.http.*
import zio.json.ast.Json
import zio.test.*
import ApiTestSupport.*

object AuthEndpointsSpec extends ZIOSpecDefault:
  private val authPath = s"$prefix/auth"

  def spec = suite("Authentication and user isolation HTTP endpoints")(
    test("registers a new user and rejects duplicate usernames") {
      seed {
        for
          created <- call(
            s"$authPath/register",
            Method.POST,
            """{"username":"alice","password":"strong-password"}""",
            auth = false
          )
          duplicate <- call(
            s"$authPath/register",
            Method.POST,
            """{"username":"alice","password":"other-password"}""",
            auth = false
          )
          invalid <- call(
            s"$authPath/register",
            Method.POST,
            """{"username":"a","password":"123"}""",
            auth = false
          )
        yield assertTrue(
          created.status == Status.Created,
          created.text("user", "username").contains("alice"),
          created.text("token").exists(_.nonEmpty),
          duplicate.status == Status.Conflict,
          duplicate.error("USERNAME_TAKEN"),
          invalid.status == Status.BadRequest,
          invalid.error("VALIDATION_ERROR")
        )
      }
    },
    test("logs in with valid credentials and rejects invalid credentials") {
      seed {
        for
          _ <- call(
            s"$authPath/register",
            Method.POST,
            """{"username":"bob","password":"secret-password"}""",
            auth = false
          )
          ok <- call(
            s"$authPath/login",
            Method.POST,
            """{"username":"bob","password":"secret-password"}""",
            auth = false
          )
          wrongPass <- call(
            s"$authPath/login",
            Method.POST,
            """{"username":"bob","password":"wrong-password"}""",
            auth = false
          )
          unknownUser <- call(
            s"$authPath/login",
            Method.POST,
            """{"username":"nobody","password":"secret-password"}""",
            auth = false
          )
        yield assertTrue(
          ok.status == Status.Ok,
          ok.text("user", "username").contains("bob"),
          ok.text("token").exists(_.nonEmpty),
          wrongPass.status == Status.Unauthorized,
          wrongPass.error("INVALID_CREDENTIALS"),
          unknownUser.status == Status.Unauthorized,
          unknownUser.error("INVALID_CREDENTIALS")
        )
      }
    },
    test("denies access without a valid bearer token on protected routes") {
      seed {
        val badToken = bearer("tok_nonexistent_token")
        for
          noProjects <- call(s"$prefix/projects", auth = false)
          noRequests <- call(s"$prefix/requests", auth = false)
          noStats <- call(s"$prefix/stats", auth = false)
          invalidToken <- call(s"$prefix/projects", headers = badToken, auth = false)
        yield assertTrue(
          noProjects.status == Status.Unauthorized,
          noProjects.error("UNAUTHORIZED"),
          noRequests.status == Status.Unauthorized,
          noRequests.error("UNAUTHORIZED"),
          noStats.status == Status.Unauthorized,
          noStats.error("UNAUTHORIZED"),
          invalidToken.status == Status.Unauthorized,
          invalidToken.error("UNAUTHORIZED")
        )
      }
    },
    test("isolates projects, requests and statistics between two distinct users") {
      val requestId = "39b51cec-e71a-4df7-8fa0-7ba0112dc987"
      seed {
        for
          aliceReg <- call(
            s"$authPath/register",
            Method.POST,
            """{"username":"alice-iso","password":"password123"}""",
            auth = false
          )
          bobReg <- call(
            s"$authPath/register",
            Method.POST,
            """{"username":"bob-iso","password":"password123"}""",
            auth = false
          )
          aliceHeaders = bearer(aliceReg.text("token").getOrElse(""))
          bobHeaders = bearer(bobReg.text("token").getOrElse(""))

          aliceProjectId <- project("Alice Secret Project", headers = aliceHeaders)
          createReq <- call(
            s"$prefix/requests",
            Method.POST,
            s"""{"id":"$requestId","projectId":"$aliceProjectId","provider":"anthropic","model":"claude-opus-5-5","inputTokens":1000,"outputTokens":500,"status":"SUCCESS","source":"EXTERNAL","occurredAt":"2026-12-04T10:30:00Z"}""",
            headers = aliceHeaders
          )

          aliceProjects <- call(s"$prefix/projects", headers = aliceHeaders)
          bobProjects <- call(s"$prefix/projects", headers = bobHeaders)
          bobRequests <- call(s"$prefix/requests", headers = bobHeaders)
          bobGetOne <- call(s"$prefix/requests/$requestId", headers = bobHeaders)
          bobStats <- call(s"$prefix/stats", headers = bobHeaders)
        yield assertTrue(
          createReq.status == Status.Created,
          aliceProjects.body.contains("Alice Secret Project"),
          bobProjects.status == Status.Ok,
          !bobProjects.body.contains("Alice Secret Project"),
          bobRequests.status == Status.Ok,
          bobRequests.json("pagination", "total").contains(Json.Num(0)),
          bobGetOne.status == Status.NotFound,
          bobGetOne.error("REQUEST_NOT_FOUND"),
          bobStats.status == Status.Ok,
          bobStats.json("summary", "requestCount").contains(Json.Num(0))
        )
      }
    }
  )