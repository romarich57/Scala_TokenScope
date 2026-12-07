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
      ?? Doc.p(
        "Whether the signed-in user receives telemetry, and their last accepted observations; not proof of CLI configuration."
      ),
    Status.Unauthorized
  )
  val settings = ApiErrors.endpoint(
    Endpoint(RoutePattern.PUT / path / "settings")
      .in[TelemetrySettingsBody](ApiWire.json)
      .out[TelemetrySettingsResponse](ApiWire.json)
      ?? Doc.p("Switch telemetry reception on or off for the signed-in user; off initially."),
    Status.BadRequest,
    Status.Unauthorized,
    Status.RequestEntityTooLarge
  )
  val logs = ApiErrors.endpoint(
    Endpoint(RoutePattern.POST / path / "v1" / "logs")
      .auth(AuthType.Bearer)
      .in[OtlpLogsBody](ApiWire.json)
      .out[OtlpLogsResponse](ApiWire.json)
      ?? Doc.p(
        "OTLP/JSON metadata relayed by the Collector, at most 1 MiB. The bearer is the user's personal telemetry token; rows go to that account. Unknown fields are ignored. intValue accepts decimal strings or JSON integers. Partial success counts permanent rejections; retries are idempotent. Reception switched off returns 400."
      ),
    Status.BadRequest,
    Status.Unauthorized,
    Status.RequestEntityTooLarge
  )
  private val eventStream = MediaType.text.`event-stream`
  val events = ApiErrors.endpoint(
    Endpoint(RoutePattern.GET / path / "events")
      .out[String](eventStream)(using ApiWire.rawText(eventStream), summon)
      ?? Doc.p(
        "Persistent SSE for the signed-in user: ready, usage-changed and heartbeat comments. No consumption data. Up to 32 subscriptions; excess connections close. Reconnect refetches REST; no replay."
      ),
    Status.Unauthorized
  )
