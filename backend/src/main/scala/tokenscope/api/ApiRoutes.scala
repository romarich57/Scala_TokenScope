package tokenscope.api

import tokenscope.application.demo.DemoService
import tokenscope.application.service.*
import zio.{NonEmptyChunk, UIO}
import zio.http.*
import zio.http.codec.CodecConfig
import zio.schema.codec.JsonCodec

/** Assembles every HTTP route with the cross-cutting rules: error mapping, session authentication,
  * body size limit, JSON codec settings and CORS.
  */
object ApiRoutes:
  type Services = AuthService & RequestService & StatsService & ProjectService & ProviderService &
    ModelService & DemoService & ImportService & TelemetryService

  def routes(
      storage: String,
      ready: UIO[Boolean],
      origins: Set[String]
  ): Routes[Services, Nothing] =
    // CORS is limited to the configured origins (the Vite dev server by default). Credentials are
    // allowed so the browser sends and stores the HttpOnly session cookie. Content-Disposition is
    // exposed for the CSV file name.
    val cors = Middleware.cors(
      Middleware.CorsConfig(
        allowedOrigin = origin =>
          Option.when(origins.contains(Header.Origin.render(origin)))(
            Header.AccessControlAllowOrigin.Specific(origin)
          ),
        allowCredentials = Header.AccessControlAllowCredentials.Allow,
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
    // Public routes do not require a session cookie. Telemetry logs come from the Collector, not a
    // browser: they are authenticated by the user's telemetry token instead.
    val publicApi =
      AuthEndpoints.publicRoutes ++ TelemetryEndpoints.publicRoutes ++ HealthEndpoints.routes ++
        HealthEndpoints.readiness(storage, ready) ++ ApiDocs.routes

    // Every other /api/v1 route requires a valid session cookie and receives the current UserId.
    val protectedApi =
      (AuthEndpoints.protectedRoutes ++ RequestEndpoints.routes ++ CsvEndpoints.routes ++
        StatsEndpoints.routes ++ ProjectEndpoints.routes ++ ProviderEndpoints.routes ++
        ModelEndpoints.routes ++ DemoEndpoints.routes ++ ImportEndpoints.routes ++
        TelemetryEndpoints.protectedRoutes) @@
        AuthMiddleware.requireUser

    val api = publicApi ++ protectedApi

    // The size limit wraps each handler, so it runs before any body decoding. CORS wraps
    // everything, error responses included.
    (api
      .handleErrorCauseZIO(ApiErrors.unexpected)
      .transform(RequestLimit(_)) @@ CodecConfig.withConfig(codecs)) @@ cors
