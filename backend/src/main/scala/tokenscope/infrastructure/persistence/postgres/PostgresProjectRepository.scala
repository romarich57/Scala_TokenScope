package tokenscope.infrastructure.persistence.postgres

import java.sql.PreparedStatement
import tokenscope.application.repository.ProjectRepository
import tokenscope.domain.error.AppError
import tokenscope.domain.model.{Project, ProjectId}
import zio.{IO, URLayer, ZLayer}

final class PostgresProjectRepository(database: Database) extends ProjectRepository:
  private val insert =
    "INSERT INTO projects (id, name, slug, description, local_path, created_at) VALUES (?, ?, ?, ?, ?, ?)"

  def list: IO[AppError, List[Project]] =
    database.transaction(connection =>
      Jdbc.query(connection, "SELECT * FROM projects ORDER BY slug")(Jdbc.noParameters)(
        Jdbc.all(_)(RowMappers.project)
      )
    )

  def findById(id: ProjectId): IO[AppError, Option[Project]] =
    database.transaction(connection =>
      Jdbc.query(connection, "SELECT * FROM projects WHERE id = ?")(_.setObject(1, id.value))(
        Jdbc.first(_)(RowMappers.project)
      )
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

  private def bind(statement: PreparedStatement, project: Project): Unit =
    statement.setObject(1, project.id.value)
    statement.setString(2, project.name)
    statement.setString(3, project.slug)
    Jdbc.optionalString(statement, 4, project.description)
    Jdbc.optionalString(statement, 5, project.localPath)
    Jdbc.writeInstant(statement, 6, project.createdAt)

object PostgresProjectRepository:
  val layer: URLayer[Database, ProjectRepository] =
    ZLayer.fromFunction(new PostgresProjectRepository(_))
