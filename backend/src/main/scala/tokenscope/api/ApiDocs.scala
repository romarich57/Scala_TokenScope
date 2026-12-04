package tokenscope.api

import zio.http.*
import zio.http.codec.PathCodec
import zio.http.endpoint.openapi.{OpenAPIGen, SwaggerUI}

/** Swagger UI served on `/docs` (PRD §18), generated from the declared endpoints. */
object ApiDocs:

  private val openApi =
    OpenAPIGen.fromEndpoints(
      title = "TokenScope API",
      version = "0.1.0",
      HealthEndpoints.health
    )

  val routes: Routes[Any, Response] = SwaggerUI.routes(PathCodec.path("docs"), openApi)
