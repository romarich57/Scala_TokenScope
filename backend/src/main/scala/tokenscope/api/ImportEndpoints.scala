package tokenscope.api

import tokenscope.api.dto.{ImportResponse, ImportStatusResponse}
import tokenscope.application.service.ImportService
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
    Status.Conflict,
    Status.NotFound,
    Status.RequestEntityTooLarge
  )
  private[api] val status = ApiErrors.endpoint(
    Endpoint(RoutePattern.GET / path / "status").out[ImportStatusResponse](ApiWire.json)
      ?? Doc.p("Return the local import state and detected sources.")
  )

  val routes: Routes[ImportService, Nothing] = Routes(
    runImport.implement(_ =>
      ApiErrors.map(ZIO.serviceWithZIO[ImportService](_.runOnce).map(ImportResponse.from))
    ),
    status.implement(_ =>
      ApiErrors.map(ZIO.serviceWithZIO[ImportService](_.status).map(ImportStatusResponse.from))
    )
  )
