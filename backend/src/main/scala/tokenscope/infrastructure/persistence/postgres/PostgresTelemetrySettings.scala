package tokenscope.infrastructure.persistence.postgres

import tokenscope.application.repository.TelemetrySettingsRepository
import tokenscope.domain.error.AppError
import zio.{IO, URLayer, ZLayer}

final class PostgresTelemetrySettings(database: Database) extends TelemetrySettingsRepository:
  def enabled: IO[AppError, Boolean] = database.transaction { connection =>
    Jdbc.query(connection, "SELECT enabled FROM telemetry_settings WHERE id = 1")(
      Jdbc.noParameters
    )(Jdbc.inserted(_)(_.getBoolean(1)))
  }
  def setEnabled(value: Boolean): IO[AppError, Unit] = database.transaction { connection =>
    val _ = Jdbc.execute(connection, "UPDATE telemetry_settings SET enabled = ? WHERE id = 1")(
      _.setBoolean(1, value)
    )
  }

object PostgresTelemetrySettings:
  val layer: URLayer[Database, TelemetrySettingsRepository] =
    ZLayer.fromFunction(new PostgresTelemetrySettings(_))
