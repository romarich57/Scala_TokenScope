package tokenscope.infrastructure.persistence.postgres

import org.flywaydb.core.Flyway
import tokenscope.domain.error.AppError
import zio.ZIO

object Migrations:
  val migrate: ZIO[Database, AppError, Int] =
    ZIO.serviceWithZIO[Database] { database =>
      ZIO
        .attemptBlocking {
          Flyway
            .configure()
            .dataSource(database.dataSource)
            .locations("classpath:db/migration")
            .load()
            .migrate()
            .migrationsExecuted
        }
        .tapErrorCause(cause => ZIO.logErrorCause("PostgreSQL migration failed", cause))
        .mapError(_ => AppError.StorageUnavailable("PostgreSQL migration failed"))
    }
