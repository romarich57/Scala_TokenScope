package tokenscope.infrastructure.persistence.postgres

import java.sql.PreparedStatement
import java.time.Instant
import tokenscope.application.repository.{FoundOrCreated, ModelRepository}
import tokenscope.domain.error.AppError
import tokenscope.domain.ingest.ImportedModel
import tokenscope.domain.model.{Model, ModelId, ModelPricing, ProviderId}
import zio.{IO, URLayer, ZIO, ZLayer}

/** Models in PostgreSQL, unique by ID and by (provider, technical identifier). */
final class PostgresModelRepository(database: Database) extends ModelRepository:
  private val insert =
    """INSERT INTO models (id, provider_id, name, model_identifier, input_price_per_million,
      |  output_price_per_million, cache_read_price_per_million, cache_write_price_per_million,
      |  created_at, updated_at)
      |VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""".stripMargin
  // Byte order, as in memory mode: a locale collation could sort case and hyphens differently.
  private val ordering = " ORDER BY model_identifier COLLATE \"C\", id"

  def list(providerId: Option[ProviderId]): IO[AppError, List[Model]] =
    database.transaction { connection =>
      val (sql, bind) = providerId match
        case Some(id) =>
          (
            "SELECT * FROM models WHERE provider_id = ?" + ordering,
            (s: PreparedStatement) => s.setObject(1, id.value)
          )
        case None => ("SELECT * FROM models" + ordering, Jdbc.noParameters)
      Jdbc.query(connection, sql)(bind)(Jdbc.all(_)(RowMappers.model))
    }

  def findById(id: ModelId): IO[AppError, Option[Model]] =
    find("SELECT * FROM models WHERE id = ?")(_.setObject(1, id.value))

  def findByIdentifier(providerId: ProviderId, identifier: String): IO[AppError, Option[Model]] =
    find("SELECT * FROM models WHERE provider_id = ? AND model_identifier = ?") { statement =>
      statement.setObject(1, providerId.value)
      statement.setString(2, identifier)
    }

  def create(model: Model): IO[AppError, Model] =
    database.transaction { connection =>
      SqlErrors.onWrite(SqlErrors.model(model)) {
        Jdbc.query(connection, insert + " RETURNING *")(bind(_, model))(
          Jdbc.inserted(_)(RowMappers.model)
        )
      }
    }

  def insertIfAbsent(model: Model): IO[AppError, Boolean] =
    database.transaction { connection =>
      SqlErrors.onWrite(SqlErrors.model(model)) {
        Jdbc.execute(connection, insert + " ON CONFLICT DO NOTHING")(bind(_, model)) == 1
      }
    }

  // Insert-or-ignore, then read: the unique constraint picks one creator among concurrent imports,
  // and every caller reads the same stored row.
  def findOrCreate(
      providerId: ProviderId,
      identifier: String,
      now: Instant
  ): IO[AppError, FoundOrCreated[Model]] =
    val candidate = ImportedModel.candidate(providerId, identifier, now)
    database.transaction { connection =>
      SqlErrors.onWrite(SqlErrors.model(candidate)) {
        val created =
          Jdbc.execute(connection, insert + " ON CONFLICT DO NOTHING")(bind(_, candidate)) == 1
        // Uniqueness belongs to PostgreSQL; an existing model keeps its configured prices.
        val stored = Jdbc.query(
          connection,
          "SELECT * FROM models WHERE provider_id = ? AND model_identifier = ?"
        ) { statement =>
          statement.setObject(1, providerId.value)
          statement.setString(2, identifier)
        }(Jdbc.inserted(_)(RowMappers.model))
        FoundOrCreated(stored, created)
      }
    }

  def updatePricing(
      id: ModelId,
      pricing: Option[ModelPricing],
      updatedAt: Instant
  ): IO[AppError, Model] =
    val sql = """UPDATE models SET input_price_per_million = ?, output_price_per_million = ?,
      |  cache_read_price_per_million = ?, cache_write_price_per_million = ?, updated_at = ?
      |WHERE id = ? RETURNING *""".stripMargin
    database
      .transaction { connection =>
        Jdbc.query(connection, sql) { statement =>
          Jdbc.prices(statement, 1, pricing)
          Jdbc.writeInstant(statement, 5, updatedAt)
          statement.setObject(6, id.value)
        }(Jdbc.first(_)(RowMappers.model))
      }
      .flatMap(result =>
        ZIO.fromOption(result).orElseFail(AppError.ModelNotFound(id.value.toString))
      )

  private def find(sql: String)(bind: Jdbc.Bind): IO[AppError, Option[Model]] =
    database.transaction(connection =>
      Jdbc.query(connection, sql)(bind)(Jdbc.first(_)(RowMappers.model))
    )

  private def bind(statement: PreparedStatement, model: Model): Unit =
    statement.setObject(1, model.id.value)
    statement.setObject(2, model.providerId.value)
    statement.setString(3, model.name)
    statement.setString(4, model.modelIdentifier)
    Jdbc.prices(statement, 5, model.pricing)
    Jdbc.writeInstant(statement, 9, model.createdAt)
    Jdbc.writeInstant(statement, 10, model.updatedAt)

object PostgresModelRepository:
  val layer: URLayer[Database, ModelRepository] =
    ZLayer.fromFunction(new PostgresModelRepository(_))
