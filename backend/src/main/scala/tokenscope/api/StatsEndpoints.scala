package tokenscope.api

import tokenscope.api.dto.*
import tokenscope.application.service.StatsService
import tokenscope.domain.model.UserId
import zio.ZIO
import zio.http.*
import zio.http.codec.Doc
import zio.http.endpoint.Endpoint
import ApiWire.{json, prefix}

/** Statistics endpoints. They only validate the query and format the result; every computation is
  * done by the domain.
  */
object StatsEndpoints:
  private val path = prefix / "stats"

  private[api] val report = ApiErrors.endpoint(
    Endpoint(RoutePattern.GET / path).query[FilterQuery].out[StatsResponse](json)
      ?? Doc.p("Get totals, daily series and breakdowns from one snapshot."),
    Status.BadRequest,
    Status.Unauthorized,
    Status.UnprocessableEntity
  )
  private[api] val top = ApiErrors.endpoint(
    Endpoint(RoutePattern.GET / path / "top")
      .query[FilterQuery]
      .query[RankingQuery]
      .out[TopResponse](json)
      ?? Doc.p("Rank models by consumption, cost, request count or latency."),
    Status.BadRequest,
    Status.Unauthorized,
    Status.UnprocessableEntity
  )
  private[api] val projects = ApiErrors.endpoint(
    Endpoint(RoutePattern.GET / path / "projects")
      .query[FilterQuery]
      .out[List[ProjectStatsResponse]](json)
      ?? Doc.p(
        "Get statistics for all projects, including projects with no matching consumptions."
      ),
    Status.BadRequest,
    Status.Unauthorized,
    Status.UnprocessableEntity
  )

  val routes: Routes[StatsService & UserId, Nothing] = Routes(
    report.implement(raw =>
      ApiErrors.map {
        for
          userId  <- ZIO.service[UserId]
          filters <- ZIO.fromEither(raw.validated)
          stats   <- ZIO.serviceWithZIO[StatsService](_.report(userId, filters))
        yield StatsResponse.from(stats)
      }
    ),
    top.implement { (raw, query) =>
      ApiErrors.map {
        for
          userId  <- ZIO.service[UserId]
          filters <- ZIO.fromEither(raw.validated)
          ranking <- ZIO.fromEither(query.validated)
          entries <- ZIO.serviceWithZIO[StatsService](
                       _.top(userId, filters, ranking.metric, ranking.n)
                     )
        yield TopResponse.from(ranking.metric, ranking.n, entries)
      }
    },
    projects.implement(raw =>
      ApiErrors.map {
        for
          userId  <- ZIO.service[UserId]
          filters <- ZIO.fromEither(raw.validated)
          rows    <- ZIO.serviceWithZIO[StatsService](_.projects(userId, filters))
        yield rows.map(ProjectStatsResponse.from)
      }
    )
  )