package tokenscope

import tokenscope.api.ApiRoutes
import tokenscope.application.catalog.CatalogSeeder
import tokenscope.infrastructure.config.{AppConfig, StorageMode}
import zio.*
import zio.http.Server

object Main extends ZIOAppDefault:
  override val run: ZIO[Any, Throwable, Nothing] =
    ZIO.serviceWithZIO[AppConfig](start).provide(AppConfig.layer)

  private def start(config: AppConfig): ZIO[Any, Throwable, Nothing] =
    config.storage match
      case StorageMode.Postgres =>
        ZIO.fail(
          IllegalStateException("PostgreSQL storage is implemented in lot 6; use STORAGE=memory")
        )
      case StorageMode.Memory =>
        val routes = ApiRoutes.routes("memory", ZIO.succeed(true), config.corsAllowedOrigins)
        val server =
          Server.defaultWith(_.binding("127.0.0.1", config.serverPort).enableRequestStreaming)
        (for
          _ <- CatalogSeeder.seed.mapError(error =>
            IllegalStateException(s"Catalogue initialization failed: $error")
          )
          _ <- ZIO.logInfo(
            s"TokenScope starting on 127.0.0.1:${config.serverPort} (storage: memory)"
          )
          running <- Server.serve(routes)
        yield running).provide(AppLayers.memory, server)
