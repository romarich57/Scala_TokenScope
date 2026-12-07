package tokenscope

import tokenscope.api.ApiRoutes
import tokenscope.application.catalog.CatalogSeeder
import tokenscope.application.service.ImportService
import tokenscope.domain.error.AppError
import tokenscope.domain.model.UserId
import tokenscope.infrastructure.config.{AppConfig, StorageMode}
import tokenscope.infrastructure.ingest.LocalSessionScanner
import tokenscope.infrastructure.persistence.postgres.{Database, Migrations}
import zio.*
import zio.http.Server

/** Entry point: reads the configuration, then starts the server with the chosen storage. Invalid
  * configuration stops the start with a message listing every invalid variable.
  */
object Main extends ZIOAppDefault:
  override val run: ZIO[Any, Throwable, Nothing] =
    ZIO.serviceWithZIO[AppConfig](start).provide(AppConfig.layer)

  private def start(config: AppConfig): ZIO[Any, Throwable, Nothing] =
    val server =
      Server.defaultWith(_.binding(config.serverHost, config.serverPort).enableRequestStreaming)
    val scanner = ZLayer.succeed(config.imports) >>> LocalSessionScanner.layer
    config.storage match
      case StorageMode.Memory =>
        serve(config, "memory", ZIO.succeed(true)).provide(AppLayers.memory, scanner, server)
      case StorageMode.Postgres =>
        // The schema must be current before the catalogue is seeded and requests are served.
        (for
          _ <- Migrations.migrate.mapError(startupError("Migration failed", _))
          database <- ZIO.service[Database]
          running <- serve(config, "postgres", database.ready)
        yield running).provide(
          AppLayers.postgres.mapError(startupError("PostgreSQL startup failed", _)),
          ZLayer.succeed(config.postgres),
          scanner,
          server
        )

  private def serve(
      config: AppConfig,
      storage: String,
      ready: UIO[Boolean]
  ): ZIO[AppLayers.Live & Server, Throwable, Nothing] =
    // The periodic import fiber is bound to this scope: it stops when the server stops.
    ZIO.scoped {
      for
        _ <- CatalogSeeder.seed.mapError(startupError("Catalogue initialization failed", _))
        _ <- ZIO.foreachDiscard(config.imports.interval)(interval =>
          ZIO.serviceWithZIO[ImportService](_.runPeriodically(UserId.system, interval))
        )
        _ <- ZIO.logInfo(
          s"TokenScope starting on ${config.serverHost}:${config.serverPort} (storage: $storage)"
        )
        running <- Server.serve(
          ApiRoutes.routes(storage, ready, config.corsAllowedOrigins, config.telemetryToken)
        )
      yield running
    }

  private def startupError(stage: String, error: AppError): IllegalStateException =
    IllegalStateException(s"$stage: $error")
