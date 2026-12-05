package tokenscope.infrastructure.persistence.postgres

import com.dimafeng.testcontainers.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import tokenscope.AppLayers
import tokenscope.application.catalog.CatalogSeeder
import tokenscope.domain.error.AppError
import tokenscope.infrastructure.config.PostgresConfig
import zio.{ZEnvironment, ZIO, ZLayer}

private[postgres] object PostgresFixture:
  type Services = Database & AppLayers.Repositories

  val layer: ZLayer[Any, Throwable | AppError, Services] =
    val container = ZLayer.scoped {
      for
        postgres <- ZIO.acquireRelease(
          ZIO.attempt(PostgreSQLContainer(DockerImageName.parse("postgres:18-alpine")))
        )(postgres => ZIO.attemptBlocking(postgres.stop()).orDie)
        config <- ZIO.attemptBlocking {
          postgres.start()
          PostgresConfig(
            host = postgres.container.getHost,
            port = postgres.container.getMappedPort(5432).intValue(),
            database = postgres.databaseName,
            user = postgres.username,
            password = postgres.password,
            poolSize = 16
          )
        }
      yield config
    }
    (container >>> Database.layer) >+> AppLayers.postgresRepositories

  def fresh(environment: ZEnvironment[Services]): ZLayer[Any, AppError, Services] =
    val reset = for
      database <- ZIO.service[Database]
      _ <- database.transaction { connection =>
        Jdbc.execute(connection, "TRUNCATE ai_requests, models, projects, providers CASCADE")(
          Jdbc.noParameters
        )
      }
      _ <- CatalogSeeder.seed
    yield environment
    ZLayer.fromZIOEnvironment(reset.provideEnvironment(environment))
