package tokenscope.infrastructure.persistence.postgres

import java.sql.{Connection, SQLException}
import scala.util.Using
import scala.util.control.NonFatal
import com.zaxxer.hikari.{HikariConfig, HikariDataSource}
import org.postgresql.ds.PGSimpleDataSource
import tokenscope.domain.error.AppError
import tokenscope.infrastructure.config.PostgresConfig
import zio.{IO, UIO, ZIO, ZLayer}

/** The PostgreSQL connection pool and the only way the repositories reach it. */
final class Database private (private[postgres] val dataSource: HikariDataSource):
  /** Runs `work` in one JDBC transaction on a blocking thread, so the ZIO compute pool never waits
    * on the network.
    *
    * The connection is always returned to the pool (`Using.resource`), the transaction is committed
    * only if `work` completes, and it is rolled back otherwise. Expected failures are translated: a
    * rejected write becomes its business error and a lost connection becomes `StorageUnavailable`
    * (HTTP 503). Anything else is a defect, reported as an internal error.
    */
  def transaction[A](work: Connection => A): IO[AppError, A] =
    ZIO
      .attemptBlocking {
        Using.resource(dataSource.getConnection) { connection =>
          connection.setAutoCommit(false)
          try
            val result = work(connection)
            connection.commit()
            result
          catch
            case NonFatal(error) =>
              // Roll back before releasing the connection; retain the original failure if rollback also fails.
              try connection.rollback()
              catch case NonFatal(rollback) => error.addSuppressed(rollback)
              throw error
        }
      }
      .catchAll {
        case rejected: SqlErrors.RejectedWrite                   => ZIO.fail(rejected.reason)
        case error: SQLException if SqlErrors.unavailable(error) =>
          ZIO.fail(AppError.StorageUnavailable("Could not reach PostgreSQL"))
        case error => ZIO.die(error)
      }

  /** Readiness probe (`SELECT 1`): `false` when PostgreSQL cannot be reached, never an error. */
  val ready: UIO[Boolean] =
    transaction { connection =>
      Jdbc.query(connection, "SELECT 1")(Jdbc.noParameters)(rows =>
        rows.next() && rows.getInt(1) == 1
      )
    }.foldCauseZIO(
      cause =>
        if cause.isInterruptedOnly then ZIO.interrupt
        else if cause.defects.nonEmpty then
          ZIO.logErrorCause("PostgreSQL readiness check failed", cause).as(false)
        else ZIO.succeed(false),
      ZIO.succeed(_)
    )

object Database:
  /** The pool is opened once for the application and closed when its scope ends. */
  val layer: ZLayer[PostgresConfig, AppError, Database] =
    ZLayer.scoped {
      ZIO.serviceWithZIO[PostgresConfig] { config =>
        ZIO.acquireRelease(
          ZIO
            .attemptBlocking(open(config))
            .mapError(_ => AppError.StorageUnavailable("Could not initialize the PostgreSQL pool"))
        )(database => ZIO.attemptBlocking(database.dataSource.close()).orDie)
      }
    }

  private def open(config: PostgresConfig): Database =
    val source = new PGSimpleDataSource()
    source.setServerNames(Array(config.host))
    source.setPortNumbers(Array(config.port))
    source.setDatabaseName(config.database)
    source.setUser(config.user)
    source.setPassword(config.password)
    source.setConnectTimeout(5)
    val pool = new HikariConfig()
    pool.setDataSource(source)
    pool.setPoolName("tokenscope-postgres")
    // Bounded by DB_POOL_SIZE: this also bounds the number of concurrent blocking JDBC calls.
    pool.setMaximumPoolSize(config.poolSize)
    // A request waits at most 5 s for a connection, then fails with StorageUnavailable.
    pool.setConnectionTimeout(5000L)
    // Migrations verify connectivity before serving; the pool itself can be opened lazily.
    pool.setInitializationFailTimeout(-1L)
    new Database(new HikariDataSource(pool))
