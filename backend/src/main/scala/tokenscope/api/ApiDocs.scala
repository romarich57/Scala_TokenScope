package tokenscope.api

import java.net.URLEncoder
import java.nio.charset.StandardCharsets.UTF_8
import zio.{UIO, ZIO}
import zio.http.*
import zio.http.codec.{Doc, PathCodec}
import zio.http.endpoint.Endpoint
import zio.http.endpoint.openapi.{OpenAPIGen, SwaggerUI}

/** Swagger UI on /docs and the OpenAPI document on /openapi.json, both generated from the endpoint
  * definitions so the documentation cannot drift from the routes.
  */
object ApiDocs:
  private val title = "TokenScope API"
  private val swagger = Endpoint(RoutePattern.GET / "docs")
    .out[String](MediaType.text.html)(using ApiWire.rawText(MediaType.text.html), summon)
    ?? Doc.p("Interactive Swagger UI.")
  private val spec = Endpoint(RoutePattern.GET / "openapi.json")
    .out[String](ApiWire.json)(using ApiWire.rawText(ApiWire.json), summon)
    ?? Doc.p("OpenAPI specification for this backend.")

  private lazy val openApi = OpenAPIGen.fromEndpoints(
    title = title,
    version = "0.1.0",
    HealthEndpoints.health,
    HealthEndpoints.ready,
    spec,
    swagger,
    AuthEndpoints.register,
    AuthEndpoints.login,
    AuthEndpoints.logout,
    AuthEndpoints.me,
    RequestEndpoints.create,
    RequestEndpoints.list,
    RequestEndpoints.get,
    RequestEndpoints.update,
    RequestEndpoints.delete,
    CsvEndpoints.exportCsv,
    StatsEndpoints.report,
    StatsEndpoints.top,
    StatsEndpoints.projects,
    ProjectEndpoints.list,
    ProjectEndpoints.create,
    ProviderEndpoints.list,
    ModelEndpoints.list,
    ModelEndpoints.create,
    ModelEndpoints.pricing,
    DemoEndpoints.load,
    ImportEndpoints.runImport,
    ImportEndpoints.status,
    TelemetryContract.status,
    TelemetryContract.settings,
    TelemetryContract.logs,
    TelemetryContract.events
  )

  private lazy val swaggerPage: UIO[String] =
    val generated = SwaggerUI.routes(PathCodec.path("docs"), openApi)
    val generatedSpecPath = s"/docs/${URLEncoder.encode(title, UTF_8)}.json"
    // Let ZIO HTTP render Swagger, but use the public spec URL for the actual UI.
    ZIO.scoped {
      generated
        .runZIO(Request.get(URL.root / "docs"))
        .flatMap(_.body.asString)
        .map(_.replace(generatedSpecPath, "/openapi.json"))
    }.orDie

  lazy val routes: Routes[Any, Nothing] =
    Routes(swagger.implementAsZIO(swaggerPage), spec.implementAs(openApi.toJson))
