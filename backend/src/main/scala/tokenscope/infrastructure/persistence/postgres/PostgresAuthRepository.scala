package tokenscope.infrastructure.persistence.postgres

import tokenscope.application.repository.AuthRepository
import tokenscope.domain.error.AppError
import tokenscope.domain.model.{User, UserId}
import zio.{IO, URLayer, ZLayer}

final class PostgresAuthRepository(database: Database) extends AuthRepository:
  private val insertSql =
    """INSERT INTO users (id, username, password, telemetry_token, created_at)
      |VALUES (?, ?, ?, ?, ?) RETURNING *""".stripMargin

  def create(user: User): IO[AppError, User] =
    database.transaction { connection =>
      SqlErrors.onWrite(SqlErrors.user(user)) {
        Jdbc.query(connection, insertSql) { statement =>
          statement.setObject(1, user.id.value)
          statement.setString(2, user.username)
          statement.setString(3, user.password)
          statement.setString(4, user.telemetryToken)
          Jdbc.writeInstant(statement, 5, user.createdAt)
        }(Jdbc.inserted(_)(RowMappers.user))
      }
    }

  def findByUsername(username: String): IO[AppError, Option[User]] =
    find("SELECT * FROM users WHERE username = ?")(_.setString(1, username))

  def findById(id: UserId): IO[AppError, Option[User]] =
    find("SELECT * FROM users WHERE id = ?")(_.setObject(1, id.value))

  def findByTelemetryToken(token: String): IO[AppError, Option[User]] =
    find("SELECT * FROM users WHERE telemetry_token = ?")(_.setString(1, token))

  private def find(sql: String)(bind: Jdbc.Bind): IO[AppError, Option[User]] =
    database.transaction(connection =>
      Jdbc.query(connection, sql)(bind)(Jdbc.first(_)(RowMappers.user))
    )

object PostgresAuthRepository:
  val layer: URLayer[Database, AuthRepository] =
    ZLayer.fromFunction(new PostgresAuthRepository(_))