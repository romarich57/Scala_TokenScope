package tokenscope.api

import tokenscope.api.dto.{ModelBody, ModelResponse, PricingPatch}
import tokenscope.application.service.ModelService
import zio.ZIO
import zio.http.{QueryParams as _, *}
import zio.http.codec.{Doc, PathCodec, QueryCodec}
import zio.http.endpoint.Endpoint
import ApiWire.{json, prefix}

object ModelEndpoints:
  private val path = prefix / "models"

  private[api] val list = ApiErrors.endpoint(
    Endpoint(RoutePattern.GET / path)
      .query(QueryCodec.query[String]("providerId").optional)
      .out[List[ModelResponse]](json)
      ?? Doc.p("List models, optionally restricted to one provider."),
    Status.BadRequest
  )
  private[api] val create = ApiErrors.endpoint(
    Endpoint(RoutePattern.POST / path).in[ModelBody](json).out[ModelResponse](Status.Created, json)
      ?? Doc.p("Add a model to an existing provider."),
    Status.BadRequest,
    Status.NotFound,
    Status.Conflict,
    Status.RequestEntityTooLarge
  )
  private[api] val pricing = ApiErrors.endpoint(
    Endpoint(RoutePattern.PATCH / path / PathCodec.string("id") / "pricing")
      .in[PricingPatch](json)
      .out[ModelResponse](json)
      ?? Doc.p(
        "Replace model prices or make them unknown. Historical consumptions keep their prices."
      ),
    Status.BadRequest,
    Status.NotFound,
    Status.RequestEntityTooLarge
  )

  val routes: Routes[ModelService, Nothing] = Routes(
    list.implement(raw =>
      ApiErrors.map(
        ZIO
          .fromEither(QueryParams.providerId(raw))
          .flatMap(provider =>
            ZIO.serviceWithZIO[ModelService](_.list(provider)).map(_.map(ModelResponse.from))
          )
      )
    ),
    create.implement(body =>
      ApiErrors.map(
        ZIO
          .serviceWithZIO[ModelService](
            _.create(body.providerId, body.name, body.modelIdentifier, body.pricing.map(_.toInput))
          )
          .map(ModelResponse.from)
      )
    ),
    pricing.implement { (raw, body) =>
      ApiErrors.map {
        ZIO
          .fromEither(QueryParams.modelId(raw))
          .flatMap(id =>
            ZIO
              .serviceWithZIO[ModelService](_.updatePricing(id, body.pricing.map(_.toInput)))
              .map(ModelResponse.from)
          )
      }
    }
  )
