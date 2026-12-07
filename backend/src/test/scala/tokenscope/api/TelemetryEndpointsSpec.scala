package tokenscope.api

import zio.*
import zio.http.*
import zio.test.*
import java.time.Instant
import tokenscope.application.service.TelemetryService
import tokenscope.domain.ingest.{ImportTool, TelemetryUsage}
import tokenscope.domain.model.{ProjectId, TokenUsage}
import ApiTestSupport.*

object TelemetryEndpointsSpec extends ZIOSpecDefault:
  private val secured =
    ApiRoutes.routes("memory", ZIO.succeed(true), Set(allowedOrigin), Some("test-secret"))
  def spec = suite("Telemetry receiver settings")(
    test("starts disabled and never changes settings without credentials") {
      seed {
        for
          initial <- call(s"$prefix/telemetry/status", routes = secured)
          denied <- call(
            s"$prefix/telemetry/settings",
            Method.PUT,
            "{\"enabled\":true}",
            routes = secured
          )
          after <- call(s"$prefix/telemetry/status", routes = secured)
        yield assertTrue(
          initial.status == Status.Ok,
          denied.status == Status.Unauthorized,
          initial.body == after.body,
          initial.body.contains("\"enabled\":false")
        )
      }
    },
    test("concurrent retransmissions insert once; disabling rejects subsequent ingestion") {
      seed {
        for
          rawProject <- project("Telemetry test")
          owner <- ZIO.fromOption(ProjectId.fromString(rawProject))
          service <- ZIO.service[TelemetryService]
          entry = TelemetryUsage(
            ImportTool.ClaudeCode,
            "telemetry:test:request",
            owner,
            "telemetry-test-model",
            TokenUsage(10, 5, 8, 2),
            Instant.parse("2026-12-06T12:00:00Z"),
            None
          )
          _ <- service.setEnabled(true)
          inserted <- ZIO.foreachPar(1 to 8)(_ => service.ingest(List(entry)))
          _ <- service.setEnabled(false)
          rejected <- service.ingest(List(entry.copy(identity = "another-request"))).either
          state <- service.status
        yield assertTrue(
          inserted.sum == 1,
          rejected.isLeft,
          !state.enabled,
          state.lastClaude.nonEmpty
        )
      }
    },
    test("SSE fans out, heartbeats, reconnects and frees bounded subscriptions") {
      seed {
        ZIO.scoped {
          for
            rawProject <- project("Stream test")
            owner <- ZIO.fromOption(ProjectId.fromString(rawProject))
            service <- ZIO.service[TelemetryService]
            _ <- service.setEnabled(true)
            queue1 <- Queue.unbounded[String]
            queue2 <- Queue.unbounded[String]
            first <- service.events.foreach(queue1.offer(_).unit).forkScoped
            ready1 <- queue1.take
            second <- service.events.foreach(queue2.offer(_).unit).forkScoped
            ready2 <- queue2.take
            _ <- service.ingest(List(TelemetryUsage(ImportTool.ClaudeCode, "stream-test", owner,
              "stream-model", TokenUsage(1, 1, 0, 0), Instant.parse("2026-12-06T12:00:00Z"), None)))
            change1 <- queue1.take
            change2 <- queue2.take
            _ <- TestClock.adjust(15.seconds)
            heartbeat <- queue2.take
            _ <- first.interrupt
            reconnected <- service.events.take(1).runCollect
            _ <- second.interrupt
            holders <- ZIO.foreach(1 to 32) { _ =>
              for
                queue <- Queue.unbounded[String]
                fiber <- service.events.foreach(queue.offer(_).unit).forkScoped
                _ <- queue.take
              yield fiber
            }
            excess <- service.events.runCollect
            _ <- holders.headOption.fold(ZIO.unit)(_.interrupt.unit)
            released <- service.events.take(1).runCollect
          yield assertTrue(ready1.contains("ready"), ready2.contains("ready"),
            change1 == change2, change1 == "event: usage-changed\ndata: {}\n\n",
            heartbeat == ": heartbeat\n\n", reconnected.nonEmpty, excess.isEmpty, released.nonEmpty)
        }
      }
    },
    test("contracts appear in OpenAPI and settings reject extra fields") {
      seed {
        for
          docs <- call("/openapi.json", routes = secured)
          invalid <- call(s"$prefix/telemetry/settings", Method.PUT, "{\"enabled\":true,\"extra\":1}",
            Headers(Header.Custom("Authorization", "Bearer test-secret")), secured)
        yield assertTrue(docs.body.contains("/api/v1/telemetry/status"),
          docs.body.contains("/api/v1/telemetry/events"), docs.body.contains("/api/v1/telemetry/v1/logs"),
          docs.body.contains("bearer"), invalid.status == Status.BadRequest)
      }
    },
    test("authenticated settings change is observable") {
      seed {
        for
          changed <- call(
            s"$prefix/telemetry/settings",
            Method.PUT,
            "{\"enabled\":true}",
            Headers(Header.Custom("Authorization", "Bearer test-secret")),
            secured
          )
          after <- call(s"$prefix/telemetry/status", routes = secured)
        yield assertTrue(changed.status == Status.Ok, after.body.contains("\"enabled\":true"))
      }
    }
  )
