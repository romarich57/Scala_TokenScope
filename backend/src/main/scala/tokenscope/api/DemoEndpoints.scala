package tokenscope.api

import tokenscope.api.dto.DemoResponse
import tokenscope.application.demo.DemoService
import tokenscope.domain.model.UserId
import zio.ZIO
import zio.http.*
import zio.http.codec.Doc
import zio.http.endpoint.Endpoint
import ApiWire.{json, prefix}

/** Explicit loading of the demo dataset (PRD FR-09), never triggered automatically. */
object DemoEndpoints:
  private[api] val load = ApiErrors.endpoint(
    Endpoint(RoutePattern.POST / prefix / "demo" / "load").out[DemoResponse](json)
      ?? Doc.p("Load the explicitly labelled demo dataset without duplicating existing entries."),
    Status.Unauthorized,
    Status.NotFound,
    Status.RequestEntityTooLarge
  )

  val routes: Routes[DemoService & UserId, Nothing] = Routes(
    load.implement(_ =>
      ApiErrors.map(
        for
          userId <- ZIO.service[UserId]
          loaded <- ZIO.serviceWithZIO[DemoService](_.load(userId))
        yield DemoResponse.from(loaded)
      )
    )
  )
