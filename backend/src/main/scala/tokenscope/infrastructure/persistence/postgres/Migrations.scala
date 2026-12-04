package tokenscope.infrastructure.persistence.postgres

import org.flywaydb.core.Flyway
import tokenscope.domain.error.AppError
import zio.ZIO

object Migrations:
  /** Applies the pending Flyway migrations before the server starts and returns how many ran.
    * Applied migrations are never edited: a schema change is a new `V<n>__*.sql` file.
    */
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
