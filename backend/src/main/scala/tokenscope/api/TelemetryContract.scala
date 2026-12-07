package tokenscope.api

import tokenscope.api.dto.*
import zio.http.*
import zio.http.codec.Doc
import zio.http.endpoint.{AuthType, Endpoint}

/** Wire schemas for the specialized OTLP and SSE handlers. OTLP ignores unknown protobuf fields;
  * SSE streams chunks rather than a finite JSON body. Boundary tests keep these contracts aligned.
  */
private[api] object TelemetryContract:
  private val path = ApiWire.prefix / "telemetry"
  val status = ApiErrors.endpoint(
    Endpoint(RoutePattern.GET / path / "status").out[TelemetryStatusResponse](ApiWire.json)
      ?? Doc.p("Receiver preference and last accepted observations; not proof of CLI configuration.")
  )
  val settings = ApiErrors.endpoint(
    Endpoint(RoutePattern.PUT / path / "settings").auth(AuthType.Bearer)
      .in[TelemetrySettingsBody](ApiWire.json).out[TelemetrySettingsResponse](ApiWire.json)
      ?? Doc.p("Change receiver preference. Shared bearer secret required; disabled initially."),
    Status.BadRequest, Status.Unauthorized, Status.RequestEntityTooLarge
  )
  val logs = ApiErrors.endpoint(
    Endpoint(RoutePattern.POST / path / "v1" / "logs").auth(AuthType.Bearer)
      .in[OtlpLogsBody](ApiWire.json).out[OtlpLogsResponse](ApiWire.json)
      ?? Doc.p("Collector-only OTLP/JSON metadata subset, at most 1 MiB. Unknown protobuf fields are ignored. intValue accepts decimal strings or JSON integers. Partial success counts permanent rejections; 503 retries are idempotent. Disabled receiver returns 400."),
    Status.BadRequest, Status.Unauthorized, Status.RequestEntityTooLarge
  )
  private val eventStream = MediaType.text.`event-stream`
  val events = ApiErrors.endpoint(
    Endpoint(RoutePattern.GET / path / "events")
      .out[String](eventStream)(using ApiWire.rawText(eventStream), summon)
      ?? Doc.p("Persistent SSE: ready, usage-changed, and heartbeat comments. No consumption data. Up to 32 subscriptions; excess connections close. Reconnect refetches REST; no replay." )
  )
