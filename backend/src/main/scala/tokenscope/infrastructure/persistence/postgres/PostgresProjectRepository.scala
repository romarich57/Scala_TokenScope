package tokenscope.infrastructure.persistence.postgres

import java.sql.PreparedStatement
import java.time.Instant
import scala.annotation.tailrec
import tokenscope.application.repository.{FoundOrCreated, ProjectRepository}
import tokenscope.domain.error.AppError
import tokenscope.domain.ingest.ImportedProject
import tokenscope.domain.model.{Project, ProjectId, UserId}
import zio.{IO, URLayer, ZLayer}

/** Projects in PostgreSQL. ID, slug and local path are protected by unique constraints. */
final class PostgresProjectRepository(database: Database) extends ProjectRepository:
  private val insert =
    "INSERT INTO projects (id, user_id, name, slug, description, local_path, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)"

  def list(userId: UserId): IO[AppError, List[Project]] =
    database.transaction(connection =>
      Jdbc
        .query(connection, "SELECT * FROM projects WHERE user_id = ? ORDER BY slug COLLATE \"C\"")(
          _.setObject(1, userId.value)
        )(Jdbc.all(_)(RowMappers.project))
    )

  def findById(userId: UserId, id: ProjectId): IO[AppError, Option[Project]] =
    database.transaction(connection =>
      Jdbc.query(connection, "SELECT * FROM projects WHERE id = ? AND user_id = ?") { statement =>
        statement.setObject(1, id.value)
        statement.setObject(2, userId.value)
      }(Jdbc.first(_)(RowMappers.project))
    )

  def create(project: Project): IO[AppError, Project] =
    database.transaction { connection =>
      SqlErrors.onWrite(SqlErrors.project(project)) {
        Jdbc.query(connection, insert + " RETURNING *")(bind(_, project))(
          Jdbc.inserted(_)(RowMappers.project)
        )
      }
    }

  def insertIfAbsent(project: Project): IO[AppError, Boolean] =
    database.transaction(connection =>
      Jdbc.execute(connection, insert + " ON CONFLICT DO NOTHING")(bind(_, project)) == 1
    )

  // Concurrent callers for one path (PRD test H): each tries `INSERT ... ON CONFLICT DO NOTHING`.
  // While a competing transaction holds the same local path, PostgreSQL makes the others wait; once
  // it commits, they insert nothing and read the winner's row. A free path whose slug is taken by
  // another project retries with the next suffix (`-2`, `-3`, ...) in the same transaction.
  def findOrCreateByPath(
      userId: UserId,
      path: String,
      name: String,
      now: Instant
  ): IO[AppError, FoundOrCreated[Project]] =
    database.transaction { connection =>
      @tailrec def trySlug(attempt: Int): FoundOrCreated[Project] =
        val candidate = ImportedProject.candidate(userId, path, name, now, attempt)
        val created =
          Jdbc.execute(connection, insert + " ON CONFLICT DO NOTHING")(bind(_, candidate)) == 1
        // A separate statement at READ COMMITTED can see a competing transaction's winning row.
        val selected = Jdbc.query(
          connection,
          "SELECT * FROM projects WHERE user_id = ? AND local_path = ?"
        ) { statement =>
          statement.setObject(1, userId.value)
          statement.setString(2, path)
        }(Jdbc.first(_)(RowMappers.project))
        selected match
          case Some(project) => FoundOrCreated(project, created)
          case None          =>
            val idExists = Jdbc.query(connection, "SELECT 1 FROM projects WHERE id = ?")(
              _.setObject(1, candidate.id.value)
            )(_.next())
            if idExists then throw IllegalStateException("Project UUID collision")
            // Only the slug can have collided; its next suffix is allocated in this same transaction.
            trySlug(Math.incrementExact(attempt))
      trySlug(1)
    }

  private def bind(statement: PreparedStatement, project: Project): Unit =
    statement.setObject(1, project.id.value)
    statement.setObject(2, project.userId.value)
    statement.setString(3, project.name)
    statement.setString(4, project.slug)
    Jdbc.optionalString(statement, 5, project.description)
    Jdbc.optionalString(statement, 6, project.localPath)
    Jdbc.writeInstant(statement, 7, project.createdAt)

object PostgresProjectRepository:
  val layer: URLayer[Database, ProjectRepository] =
    ZLayer.fromFunction(new PostgresProjectRepository(_))
