package tokenscope.api

import tokenscope.api.dto.{ProjectBody, ProjectResponse}
import tokenscope.application.service.ProjectService
import zio.ZIO
import zio.http.*
import zio.http.codec.Doc
import zio.http.endpoint.Endpoint
import ApiWire.{json, prefix}

object ProjectEndpoints:
  private val path = prefix / "projects"

  private[api] val list = ApiErrors.endpoint(
    Endpoint(RoutePattern.GET / path).out[List[ProjectResponse]](json) ?? Doc.p("List projects.")
  )
  private[api] val create = ApiErrors.endpoint(
    Endpoint(RoutePattern.POST / path)
      .in[ProjectBody](json)
      .out[ProjectResponse](Status.Created, json)
      ?? Doc.p("Create a project with an explicit or derived slug."),
    Status.BadRequest,
    Status.Conflict,
    Status.RequestEntityTooLarge
  )

  val routes: Routes[ProjectService, Nothing] = Routes(
    list.implement(_ =>
      ApiErrors.map(ZIO.serviceWithZIO[ProjectService](_.list).map(_.map(ProjectResponse.from)))
    ),
    create.implement(body =>
      ApiErrors.map(
        ZIO
          .serviceWithZIO[ProjectService](_.create(body.name, body.slug, body.description))
          .map(ProjectResponse.from)
      )
    )
  )
