package tokenscope.infrastructure.persistence.postgres

import tokenscope.application.repository.ProviderRepository
import tokenscope.domain.error.AppError
import tokenscope.domain.model.{Provider, ProviderId}
import zio.{IO, URLayer, ZLayer}

/** Providers in PostgreSQL. They are only created by the catalogue, with `insertIfAbsent`. */
final class PostgresProviderRepository(database: Database) extends ProviderRepository:
  def list: IO[AppError, List[Provider]] =
    // Byte order, as in memory mode, whatever the database locale.
    database.transaction(connection =>
      Jdbc.query(connection, "SELECT * FROM providers ORDER BY slug COLLATE \"C\"")(
        Jdbc.noParameters
      )(
        Jdbc.all(_)(RowMappers.provider)
      )
    )

  def findById(id: ProviderId): IO[AppError, Option[Provider]] =
    find("SELECT * FROM providers WHERE id = ?")(_.setObject(1, id.value))

  def findBySlug(slug: String): IO[AppError, Option[Provider]] =
    find("SELECT * FROM providers WHERE slug = ?")(_.setString(1, slug))

  def insertIfAbsent(provider: Provider): IO[AppError, Boolean] =
    database.transaction(connection =>
      Jdbc.execute(
        connection,
        "INSERT INTO providers (id, name, slug, created_at) VALUES (?, ?, ?, ?) ON CONFLICT DO NOTHING"
      ) { statement =>
        statement.setObject(1, provider.id.value)
        statement.setString(2, provider.name)
        statement.setString(3, provider.slug)
        Jdbc.writeInstant(statement, 4, provider.createdAt)
      } == 1
    )

  private def find(sql: String)(bind: Jdbc.Bind): IO[AppError, Option[Provider]] =
    database.transaction(connection =>
      Jdbc.query(connection, sql)(bind)(Jdbc.first(_)(RowMappers.provider))
    )

object PostgresProviderRepository:
  val layer: URLayer[Database, ProviderRepository] =
    ZLayer.fromFunction(new PostgresProviderRepository(_))
