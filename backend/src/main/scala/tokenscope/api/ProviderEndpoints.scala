package tokenscope.api

import tokenscope.api.dto.ProviderResponse
import tokenscope.application.service.ProviderService
import zio.ZIO
import zio.http.*
import zio.http.codec.Doc
import zio.http.endpoint.Endpoint
import ApiWire.{json, prefix}

object ProviderEndpoints:
  private[api] val list = ApiErrors.endpoint(
    Endpoint(RoutePattern.GET / prefix / "providers").out[List[ProviderResponse]](json) ?? Doc.p(
      "List the providers in the catalogue."
    )
  )

  val routes: Routes[ProviderService, Nothing] = Routes(
    list.implement(_ =>
      ApiErrors.map(ZIO.serviceWithZIO[ProviderService](_.list).map(_.map(ProviderResponse.from)))
    )
  )
