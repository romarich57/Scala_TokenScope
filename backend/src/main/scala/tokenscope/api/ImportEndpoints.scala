package tokenscope.api

import tokenscope.api.dto.{ImportResponse, ImportStatusResponse}
import tokenscope.application.service.ImportService
import tokenscope.domain.model.UserId
import zio.ZIO
import zio.http.*
import zio.http.codec.Doc
import zio.http.endpoint.Endpoint

/** Manual trigger and status of the local import. A trigger received while an import is running
  * fails at once with 409 IMPORT_ALREADY_RUNNING instead of waiting for it.
  */
object ImportEndpoints:
  private val path = ApiWire.prefix / "imports" / "local"

  private[api] val runImport = ApiErrors.endpoint(
    Endpoint(RoutePattern.POST / path).out[ImportResponse](ApiWire.json)
      ?? Doc.p("Import local Claude Code and Codex session usage."),
    Status.Unauthorized,
    Status.Conflict,
    Status.NotFound,
    Status.RequestEntityTooLarge
  )
  private[api] val status = ApiErrors.endpoint(
    Endpoint(RoutePattern.GET / path / "status").out[ImportStatusResponse](ApiWire.json)
      ?? Doc.p("Return the local import state and detected sources."),
    Status.Unauthorized
  )

  val routes: Routes[ImportService & UserId, Nothing] = Routes(
    runImport.implement(_ =>
      ApiErrors.map(
        for
          userId <- ZIO.service[UserId]
          res <- ZIO.serviceWithZIO[ImportService](_.runOnce(userId))
        yield ImportResponse.from(res)
      )
    ),
    status.implement(_ =>
      ApiErrors.map(
        for
          userId <- ZIO.service[UserId]
          status <- ZIO.serviceWithZIO[ImportService](_.status(userId))
        yield ImportStatusResponse.from(status)
      )
    )
  )
