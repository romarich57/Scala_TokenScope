package tokenscope.api

import java.time.Instant
import tokenscope.application.service.{AuthService, TelemetryService}
import tokenscope.domain.ingest.{ImportTool, TelemetryUsage}
import tokenscope.domain.model.{ProjectId, TokenUsage}
import zio.*
import zio.http.*
import zio.test.*
import ApiTestSupport.*

object TelemetryEndpointsSpec extends ZIOSpecDefault:
  private val telemetry = s"$prefix/telemetry"

  private def logs(requestId: String, project: Option[String] = None): String =
    val projectAttribute =
      project.fold("")(id => s"""{"key":"tokenscope.project_id","value":{"stringValue":"$id"}},""")
    s"""{"resourceLogs":[{"scopeLogs":[{"logRecords":[{"attributes":[$projectAttribute
      {"key":"event.name","value":{"stringValue":"api_request"}},
      {"key":"session.id","value":{"stringValue":"session-1"}},
      {"key":"request_id","value":{"stringValue":"$requestId"}},
      {"key":"model","value":{"stringValue":"claude-sonnet-5-5"}},
      {"key":"event.timestamp","value":{"stringValue":"2026-12-07T10:00:00Z"}},
      {"key":"input_tokens","value":{"intValue":"100"}},
      {"key":"output_tokens","value":{"intValue":"50"}},
      {"key":"cache_read_tokens","value":{"intValue":"10"}},
      {"key":"cache_creation_tokens","value":{"intValue":"5"}}]}]}]}]}"""

  private def bearer(token: String): Headers = Headers("authorization", s"Bearer $token")

  private def send(body: String, token: String) =
    call(s"$telemetry/v1/logs", Method.POST, body, headers = bearer(token), auth = false)

  private def enable(on: Boolean, cookie: Headers = Headers.empty) =
    call(s"$telemetry/settings", Method.PUT, s"""{"enabled":$on}""", headers = cookie)

  private def myToken = call(s"$prefix/auth/me").map(_.text("telemetryToken").getOrElse(""))

  private def account(name: String) =
    ZIO
      .serviceWithZIO[AuthService](auth => auth.register(name, "pw") *> auth.login(name, "pw"))
      .mapError(error => IllegalStateException(error.toString))
      .map((session, user) => (sessionCookie(session), user))

  private def usage(identity: String, project: Option[ProjectId] = None) = TelemetryUsage(
    ImportTool.ClaudeCode,
    identity,
    project,
    "telemetry-test-model",
    TokenUsage(10, 5, 8, 2),
    Instant.parse("2026-12-06T12:00:00Z"),
    None
  )

  def spec = suite("Telemetry reception per user")(
    test("logs need a known telemetry token, and reception switched on by its owner") {
      seed {
        for
          token <- myToken
          missing <- call(s"$telemetry/v1/logs", Method.POST, logs("r1"), auth = false)
          unknown <- send(logs("r1"), "tok_unknown")
          off <- send(logs("r1"), token)
          initial <- call(s"$telemetry/status")
          switched <- enable(on = true)
          first <- send(logs("r1"), token)
          again <- send(logs("r1"), token)
          status <- call(s"$telemetry/status")
          rows <- call(s"$prefix/requests?source=CLAUDE_TELEMETRY")
          imported <- call(s"$prefix/requests?source=CLAUDE_CODE")
          projects <- call(s"$prefix/projects")
        yield assertTrue(
          missing.status == Status.Unauthorized,
          unknown.status == Status.Unauthorized,
          off.status == Status.BadRequest,
          initial.body.contains("\"enabled\":false"),
          switched.status == Status.Ok,
          first.status == Status.Ok && first.body == "{}",
          again.status == Status.Ok,
          status.body.contains("\"enabled\":true"),
          !status.body.contains("\"lastClaude\":null"),
          rows.body.contains("\"total\":1"),
          rows.body.contains("\"source\":\"CLAUDE_TELEMETRY\""),
          imported.body.contains("\"total\":0"),
          rows.body.contains("\"projectName\":\"Telemetry\""),
          projects.body.contains("\"slug\":\"telemetry\"")
        )
      }
    },
    test("another user neither sees the data nor can target the owner's project") {
      seed {
        for
          token <- myToken
          _ <- enable(on = true)
          mine <- project("Mine")
          (otherCookie, other) <- account("other-user")
          _ <- enable(on = true, cookie = otherCookie)
          intrusion <- send(logs("r2", Some(mine)), other.telemetryToken)
          own <- send(logs("r3", Some(mine)), token)
          theirRows <- call(s"$prefix/requests", headers = otherCookie)
          theirStatus <- call(s"$telemetry/status", headers = otherCookie)
          myRows <- call(s"$prefix/requests?projectId=$mine")
          projects <- call(s"$prefix/projects")
        yield assertTrue(
          intrusion.status == Status.Ok,
          intrusion.body.contains("\"rejectedLogRecords\":\"1\""),
          own.body == "{}",
          theirRows.body.contains("\"total\":0"),
          theirStatus.body.contains("\"lastClaude\":null"),
          myRows.body.contains("\"total\":1"),
          myRows.body.contains("\"source\":\"CLAUDE_TELEMETRY\""),
          // A call sent to a chosen project never creates the default "Telemetry" project.
          !projects.body.contains("\"slug\":\"telemetry\"")
        )
      }
    },
    test("status, settings and events require a session; settings reject extra fields") {
      seed {
        for
          status <- call(s"$telemetry/status", auth = false)
          settings <- call(s"$telemetry/settings", Method.PUT, """{"enabled":true}""", auth = false)
          events <- call(s"$telemetry/events", auth = false)
          extra <- call(s"$telemetry/settings", Method.PUT, """{"enabled":true,"extra":1}""")
          docs <- call("/openapi.json", auth = false)
        yield assertTrue(
          status.status == Status.Unauthorized,
          settings.status == Status.Unauthorized,
          events.status == Status.Unauthorized,
          extra.status == Status.BadRequest,
          docs.body.contains("/api/v1/telemetry/status"),
          docs.body.contains("/api/v1/telemetry/events"),
          docs.body.contains("/api/v1/telemetry/v1/logs"),
          docs.body.contains("bearer")
        )
      }
    },
    test("concurrent retransmissions insert once; switching off rejects later batches") {
      seed {
        for
          (_, user) <- account("retry-user")
          service <- ZIO.service[TelemetryService]
          _ <- service.setEnabled(user.id, true)
          inserted <- ZIO.foreachPar(1 to 8)(_ => service.ingest(user.id, List(usage("same"))))
          _ <- service.setEnabled(user.id, false)
          rejected <- service.ingest(user.id, List(usage("another"))).either
          state <- service.status(user.id)
        yield assertTrue(
          inserted.sum == 1,
          rejected.isLeft,
          !state.enabled,
          state.lastClaude.nonEmpty
        )
      }
    },
    test("SSE notifies only the owner, heartbeats and frees bounded subscriptions") {
      seed {
        ZIO.scoped {
          for
            (_, owner) <- account("sse-owner")
            (_, other) <- account("sse-other")
            service <- ZIO.service[TelemetryService]
            _ <- service.setEnabled(owner.id, true)
            mine <- Queue.unbounded[String]
            theirs <- Queue.unbounded[String]
            first <- service.events(owner.id).foreach(mine.offer(_).unit).forkScoped
            readyMine <- mine.take
            _ <- service.events(other.id).foreach(theirs.offer(_).unit).forkScoped
            readyTheirs <- theirs.take
            _ <- service.ingest(owner.id, List(usage("sse")))
            change <- mine.take
            _ <- TestClock.adjust(15.seconds)
            theirNext <- theirs.take
            _ <- first.interrupt
            reconnected <- service.events(owner.id).take(1).runCollect
            holders <- ZIO.foreach(1 to 31) { _ =>
              for
                queue <- Queue.unbounded[String]
                fiber <- service.events(owner.id).foreach(queue.offer(_).unit).forkScoped
                _ <- queue.take
              yield fiber
            }
            excess <- service.events(owner.id).runCollect
            _ <- holders.headOption.fold(ZIO.unit)(_.interrupt.unit)
            released <- service.events(owner.id).take(1).runCollect
          yield assertTrue(
            readyMine.contains("ready"),
            readyTheirs.contains("ready"),
            change == "event: usage-changed\ndata: {}\n\n",
            theirNext == ": heartbeat\n\n",
            reconnected.nonEmpty,
            excess.isEmpty,
            released.nonEmpty
          )
        }
      }
    }
  )
