package tokenscope.api

import tokenscope.application.demo.DemoService
import tokenscope.application.service.*
import zio.{NonEmptyChunk, UIO}
import zio.http.*
import zio.http.codec.CodecConfig
import zio.schema.codec.JsonCodec

/** Assembles every HTTP route with the cross-cutting rules: error mapping, body size limit, JSON
  * codec settings and CORS.
  */
object ApiRoutes:
  type Services = RequestService & StatsService & ProjectService & ProviderService & ModelService &
    DemoService & ImportService & TelemetryService

  def routes(
      storage: String,
      ready: UIO[Boolean],
      origins: Set[String],
      telemetryToken: Option[String] = None
  ): Routes[Services, Nothing] =
    // CORS is limited to the configured origins (the Vite dev server by default). The API uses no
    // cookies, so credentials stay disallowed. Content-Disposition is exposed for the CSV file name.
    val cors = Middleware.cors(
      Middleware.CorsConfig(
        allowedOrigin = origin =>
          Option.when(origins.contains(Header.Origin.render(origin)))(
            Header.AccessControlAllowOrigin.Specific(origin)
          ),
        allowCredentials = Header.AccessControlAllowCredentials.DoNotAllow,
        exposedHeaders =
          Header.AccessControlExposeHeaders.Some(NonEmptyChunk("Content-Disposition"))
      )
    )
    // Unknown values and empty collections are explicit in responses; optional input fields may be omitted.
    val codecs = CodecConfig(
      explicitEmptyCollections = JsonCodec.ExplicitConfig(encoding = true, decoding = false),
      explicitNulls = JsonCodec.ExplicitConfig(encoding = true, decoding = true),
      rejectExtraFields = true
    )
    val api =
      RequestEndpoints.routes ++ CsvEndpoints.routes ++ StatsEndpoints.routes ++ ProjectEndpoints.routes ++
        ProviderEndpoints.routes ++ ModelEndpoints.routes ++ DemoEndpoints.routes ++ ImportEndpoints.routes ++
        TelemetryEndpoints.routes(telemetryToken) ++ HealthEndpoints.routes ++ HealthEndpoints
          .readiness(storage, ready) ++ ApiDocs.routes
    // The size limit wraps each handler, so it runs before any body decoding. CORS wraps
    // everything, error responses included.
    (api
      .handleErrorCauseZIO(ApiErrors.unexpected)
      .transform(RequestLimit(_)) @@ CodecConfig.withConfig(codecs)) @@ cors
