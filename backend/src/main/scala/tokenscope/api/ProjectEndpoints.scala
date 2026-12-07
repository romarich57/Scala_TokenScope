package tokenscope.api

import tokenscope.api.dto.{ProjectBody, ProjectResponse}
import tokenscope.application.service.ProjectService
import tokenscope.domain.model.UserId
import zio.ZIO
import zio.http.*
import zio.http.codec.Doc
import zio.http.endpoint.Endpoint
import ApiWire.{json, prefix}

object ProjectEndpoints:
  private val path = prefix / "projects"

  private[api] val list = ApiErrors.endpoint(
    Endpoint(RoutePattern.GET / path).out[List[ProjectResponse]](json) ?? Doc.p("List projects."),
    Status.Unauthorized
  )
  private[api] val create = ApiErrors.endpoint(
    Endpoint(RoutePattern.POST / path)
      .in[ProjectBody](json)
      .out[ProjectResponse](Status.Created, json)
      ?? Doc.p("Create a project with an explicit or derived slug."),
    Status.BadRequest,
    Status.Unauthorized,
    Status.Conflict,
    Status.RequestEntityTooLarge
  )

  val routes: Routes[ProjectService & UserId, Nothing] = Routes(
    list.implement(_ =>
      ApiErrors.map(
        for
          userId   <- ZIO.service[UserId]
          projects <- ZIO.serviceWithZIO[ProjectService](_.list(userId))
        yield projects.map(ProjectResponse.from)
      )
    ),
    create.implement(body =>
      ApiErrors.map(
        for
          userId  <- ZIO.service[UserId]
          created <- ZIO.serviceWithZIO[ProjectService](
                       _.create(userId, body.name, body.slug, body.description)
                     )
        yield ProjectResponse.from(created)
      )
    )
  )