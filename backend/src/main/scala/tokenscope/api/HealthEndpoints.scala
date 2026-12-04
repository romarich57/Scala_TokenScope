package tokenscope.api

import zio.*
import zio.http.*
import zio.http.codec.Doc
import zio.http.endpoint.*
import zio.schema.*

final case class HealthStatus(status: String) derives Schema

/** Liveness probe (PRD §11.9): answers as long as the backend process is running.
  *
  * Endpoints are declared with the ZIO HTTP `Endpoint` API, so that the OpenAPI contract is derived
  * from the same values that drive routing (PRD §8.2) and cannot drift from the implementation.
  */
object HealthEndpoints:

  val health: Endpoint[Unit, Unit, ZNothing, HealthStatus, AuthType.None] =
    Endpoint(RoutePattern.GET / "health")
      .out[HealthStatus]
      ?? Doc.p("Returns UP while the backend process is running.")

  val routes: Routes[Any, Nothing] =
    Routes(health.implement(_ => ZIO.succeed(HealthStatus("UP"))))
