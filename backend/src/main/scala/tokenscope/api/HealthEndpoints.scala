package tokenscope.api

import zio.*
import zio.http.*
import zio.http.codec.Doc
import zio.http.endpoint.*
import zio.schema.{Schema, derived}

final case class HealthStatus(status: String) derives Schema
final case class ReadyStatus(status: String, storage: String) derives Schema

/** Liveness (/health: the process answers) and readiness (/health/ready: the configured storage can
  * serve requests, 503 otherwise).
  */
object HealthEndpoints:
  val health: Endpoint[Unit, Unit, ZNothing, HealthStatus, AuthType.None] =
    Endpoint(RoutePattern.GET / "health").out[HealthStatus](ApiWire.json)
      ?? Doc.p("Returns UP while the backend process is running.")

  val ready: Endpoint[Unit, Unit, ReadyStatus, ReadyStatus, AuthType.None] =
    Endpoint(RoutePattern.GET / "health" / "ready")
      .out[ReadyStatus](ApiWire.json)
      .outError[ReadyStatus](Status.ServiceUnavailable, ApiWire.json)
      ?? Doc.p("Report whether the configured storage can serve requests.")

  val routes: Routes[Any, Nothing] = Routes(health.implementAs(HealthStatus("UP")))

  def readiness(storage: String, check: UIO[Boolean]): Routes[Any, Nothing] =
    Routes(
      ready.implement(_ =>
        check.flatMap(up =>
          if up then ZIO.succeed(ReadyStatus("UP", storage))
          else ZIO.fail(ReadyStatus("DOWN", storage))
        )
      )
    )
