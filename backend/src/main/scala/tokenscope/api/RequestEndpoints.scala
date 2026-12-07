package tokenscope.api

import tokenscope.api.dto.*
import tokenscope.application.service.RequestService
import tokenscope.domain.model.UserId
import zio.ZIO
import zio.http.{QueryParams as _, *}
import zio.http.codec.{Doc, PathCodec, StatusCodec}
import zio.http.endpoint.Endpoint
import ApiWire.{json, prefix}

/** CRUD on consumptions. Update and delete carry the expected version: optimistic locking turns a
  * concurrent modification into 409 VERSION_CONFLICT instead of a lost update.
  */
object RequestEndpoints:
  private val path = prefix / "requests"
  private val byId = path / PathCodec.string("id")

  private[api] val create = ApiErrors.endpoint(
    Endpoint(RoutePattern.POST / path)
      .in[CreateRequestBody](json)
      .out[RequestResponse](Status.Created, json)
      ?? Doc.p("Record a consumption using the model's current prices."),
    Status.BadRequest,
    Status.Unauthorized,
    Status.NotFound,
    Status.Conflict,
    Status.RequestEntityTooLarge
  )
  private[api] val list = ApiErrors.endpoint(
    Endpoint(RoutePattern.GET / path)
      .query[FilterQuery]
      .query[PagingQuery]
      .out[RequestsResponse](json)
      ?? Doc.p("List and filter consumptions with stable pagination."),
    Status.BadRequest,
    Status.Unauthorized
  )
  private[api] val get = ApiErrors.endpoint(
    Endpoint(RoutePattern.GET / byId).out[RequestResponse](json) ?? Doc.p("Read a consumption."),
    Status.BadRequest,
    Status.Unauthorized,
    Status.NotFound
  )
  private[api] val update = ApiErrors.endpoint(
    Endpoint(RoutePattern.PUT / byId).in[UpdateRequestBody](json).out[RequestResponse](json)
      ?? Doc.p("Replace a consumption if its version still matches."),
    Status.BadRequest,
    Status.Unauthorized,
    Status.NotFound,
    Status.Conflict,
    Status.RequestEntityTooLarge
  )
  private[api] val delete = ApiErrors.endpoint(
    Endpoint(RoutePattern.DELETE / byId)
      .query[String]("expectedVersion")
      .outCodec(StatusCodec.status(Status.NoContent))
      ?? Doc.p("Delete a consumption if its version still matches."),
    Status.BadRequest,
    Status.Unauthorized,
    Status.NotFound,
    Status.Conflict
  )

  val routes: Routes[RequestService & UserId, Nothing] = Routes(
    create.implement(body =>
      ApiErrors.map(
        for
          userId  <- ZIO.service[UserId]
          created <- ZIO.serviceWithZIO[RequestService](_.create(userId, body.toInput))
        yield RequestResponse.from(created)
      )
    ),
    list.implement { (filter, paging) =>
      ApiErrors.map {
        for
          userId  <- ZIO.service[UserId]
          filters <- ZIO.fromEither(filter.validated)
          page    <- ZIO.fromEither(paging.validated)
          rows    <- ZIO.serviceWithZIO[RequestService](_.list(userId, filters, page))
        yield RequestsResponse.from(rows, page)
      }
    },
    get.implement(raw =>
      ApiErrors.map {
        for
          userId <- ZIO.service[UserId]
          id     <- ZIO.fromEither(QueryParams.requestId(raw))
          req    <- ZIO.serviceWithZIO[RequestService](_.get(userId, id))
        yield RequestResponse.from(req)
      }
    ),
    update.implement { (raw, body) =>
      ApiErrors.map {
        for
          userId  <- ZIO.service[UserId]
          id      <- ZIO.fromEither(QueryParams.requestId(raw))
          updated <- ZIO.serviceWithZIO[RequestService](_.update(userId, id, body.toInput))
        yield RequestResponse.from(updated)
      }
    },
    delete.implement { (raw, version) =>
      ApiErrors.map {
        for
          userId   <- ZIO.service[UserId]
          id       <- ZIO.fromEither(QueryParams.requestId(raw))
          expected <- ZIO.fromEither(QueryParams.expectedVersion(version))
          _        <- ZIO.serviceWithZIO[RequestService](_.delete(userId, id, expected))
        yield ()
      }
    }
  )