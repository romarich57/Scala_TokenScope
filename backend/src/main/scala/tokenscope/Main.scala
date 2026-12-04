package tokenscope

import tokenscope.api.{ApiDocs, HealthEndpoints}
import tokenscope.infrastructure.config.AppConfig
import zio.*
import zio.http.*

/** Composition root: the only place where layers are assembled (PRD §8.4). */
object Main extends ZIOAppDefault:

  private val routes: Routes[Any, Response] = HealthEndpoints.routes ++ ApiDocs.routes

  override val run: ZIO[Any, Throwable, Nothing] =
    (for
      config <- ZIO.service[AppConfig]
      _ <- ZIO.logInfo(
        s"TokenScope listening on port ${config.serverPort} (storage: ${config.storage})"
      )
      server <- Server.serve(routes).provide(Server.defaultWithPort(config.serverPort))
    yield server).provide(AppConfig.layer)
