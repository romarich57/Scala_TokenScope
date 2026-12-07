package tokenscope.infrastructure.persistence.postgres

import tokenscope.application.repository.TelemetrySettingsRepository
import tokenscope.domain.error.AppError
import tokenscope.domain.model.UserId
import zio.{IO, URLayer, ZLayer}

/** Per-user telemetry choice. The upsert is one statement, so concurrent changes for one user
  * cannot leave two rows or fail on the primary key: the last committed value wins.
  */
final class PostgresTelemetrySettings(database: Database) extends TelemetrySettingsRepository:
  def enabled(userId: UserId): IO[AppError, Boolean] =
    database.transaction { connection =>
      Jdbc
        .query(connection, "SELECT enabled FROM telemetry_settings WHERE user_id = ?")(
          _.setObject(1, userId.value)
        )(Jdbc.first(_)(_.getBoolean(1)))
        .getOrElse(false)
    }

  def setEnabled(userId: UserId, value: Boolean): IO[AppError, Unit] =
    database.transaction { connection =>
      val _ = Jdbc.execute(
        connection,
        """INSERT INTO telemetry_settings (user_id, enabled) VALUES (?, ?)
          |ON CONFLICT (user_id) DO UPDATE SET enabled = EXCLUDED.enabled""".stripMargin
      ) { statement =>
        statement.setObject(1, userId.value)
        statement.setBoolean(2, value)
      }
    }

object PostgresTelemetrySettings:
  val layer: URLayer[Database, TelemetrySettingsRepository] =
    ZLayer.fromFunction(new PostgresTelemetrySettings(_))
