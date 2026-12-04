package tokenscope.infrastructure.persistence.postgres

import java.sql.Connection
import scala.util.Using
import tokenscope.application.repository.AIRequestRepository
import tokenscope.domain.error.AppError
import tokenscope.domain.model.*
import zio.{Chunk, IO, URLayer, ZIO, ZLayer}

final class PostgresAIRequestRepository(database: Database) extends AIRequestRepository:
  private val joinedSelect = s"SELECT ${RequestSql.columns}${RequestSql.joins}"

  def create(request: AIRequest): IO[AppError, AIRequest] =
    database.transaction { connection =>
      SqlErrors.onWrite(SqlErrors.request(request)) {
        Jdbc.query(connection, RequestWrites.insertSql + " RETURNING *")(
          RequestWrites.insert(_, request)
        )(Jdbc.inserted(_)(RowMappers.request))
      }
    }

  def findById(id: RequestId): IO[AppError, Option[AIRequest]] =
    database.transaction(connection =>
      Jdbc.query(connection, "SELECT * FROM ai_requests WHERE id = ?")(_.setObject(1, id.value))(
        Jdbc.first(_)(RowMappers.request)
      )
    )

  def findViewById(id: RequestId): IO[AppError, Option[RequestView]] =
    database.transaction(connection =>
      Jdbc.query(connection, joinedSelect + " WHERE r.id = ?")(_.setObject(1, id.value))(
        Jdbc.first(_)(RowMappers.requestView)
      )
    )

  def list(filters: RequestFilters, page: PageRequest): IO[AppError, Page[RequestView]] =
    val where = RequestSql.filters(filters)
    val order = RequestSql.orderBy(page.sort, page.order)
    val sql =
      s"SELECT ${RequestSql.columns}, count(*) OVER () AS total${RequestSql.joins}${where.sql}$order LIMIT ? OFFSET ?"
    database.transaction { connection =>
      // An empty page has no window count. The fallback stays in the same snapshot.
      connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ)
      val found = Jdbc.query(connection, sql) { statement =>
        val next = where.bind(statement)
        statement.setInt(next, page.limit)
        statement.setLong(next + 1, page.offset)
      }(Jdbc.all(_)(row => (RowMappers.requestView(row), row.getLong("total"))))
      found match
        case (_, total) :: _      => Page(found.map(_._1), total)
        case Nil if page.page > 1 =>
          val count = Jdbc.query(connection, s"SELECT count(*)${RequestSql.joins}${where.sql}") {
            statement =>
              val _ = where.bind(statement)
          }(Jdbc.inserted(_)(_.getLong(1)))
          Page(Nil, count)
        case Nil => Page(Nil, 0)
    }

  def findViews(filters: RequestFilters, maxRows: Int): IO[AppError, List[RequestView]] =
    val where = RequestSql.filters(filters)
    database.transaction(connection =>
      Jdbc.query(connection, s"$joinedSelect${where.sql} LIMIT ?")(statement =>
        statement.setInt(where.bind(statement), maxRows.max(0))
      )(Jdbc.all(_)(RowMappers.requestView))
    )

  def update(request: AIRequest, expectedVersion: Long): IO[AppError, AIRequest] =
    database
      .transaction { connection =>
        SqlErrors.onWrite(SqlErrors.request(request)) {
          // Version comparison, increment and replacement happen in one conditional SQL statement.
          Jdbc
            .query(connection, RequestWrites.updateSql)(
              RequestWrites.update(_, request, expectedVersion)
            )(
              Jdbc.first(_)(RowMappers.request)
            )
            .toRight(versionFailure(connection, request.id, expectedVersion))
        }
      }
      .flatMap(ZIO.fromEither(_))

  def delete(id: RequestId, expectedVersion: Long): IO[AppError, Unit] =
    database
      .transaction { connection =>
        val removed =
          Jdbc.execute(connection, "DELETE FROM ai_requests WHERE id = ? AND version = ?") {
            statement =>
              statement.setObject(1, id.value)
              statement.setLong(2, expectedVersion)
          }
        Either.cond(removed == 1, (), versionFailure(connection, id, expectedVersion))
      }
      .flatMap(ZIO.fromEither(_))

  def insertAllIgnoringDuplicates(requests: Chunk[AIRequest]): IO[AppError, Int] =
    if requests.isEmpty then ZIO.succeed(0)
    else
      database.transaction { connection =>
        // One transaction and prepared statement per chunk. Keep each row's context for FK errors.
        Using.resource(
          connection.prepareStatement(RequestWrites.insertSql + " ON CONFLICT (id) DO NOTHING")
        ) { statement =>
          requests.foldLeft(0) { (inserted, request) =>
            RequestWrites.insert(statement, request)
            inserted + SqlErrors.onWrite(SqlErrors.request(request))(statement.executeUpdate())
          }
        }
      }

  private def versionFailure(connection: Connection, id: RequestId, expected: Long): AppError =
    Jdbc.query(connection, "SELECT version FROM ai_requests WHERE id = ?")(
      _.setObject(1, id.value)
    )(
      Jdbc.first(_)(_.getLong(1))
    ) match
      case Some(version) => AppError.VersionConflict(id, expected, version)
      case None          => AppError.RequestNotFound(id)

object PostgresAIRequestRepository:
  val layer: URLayer[Database, AIRequestRepository] =
    ZLayer.fromFunction(new PostgresAIRequestRepository(_))
