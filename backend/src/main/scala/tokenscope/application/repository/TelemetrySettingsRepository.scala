package tokenscope.application.repository

import tokenscope.domain.error.AppError
import tokenscope.domain.model.UserId
import zio.IO

/** Whether each user has switched telemetry reception on. Off for a user who never chose. The
  * choice is durable in PostgreSQL and, like every memory-mode datum, lost at a restart in memory.
  */
trait TelemetrySettingsRepository:
  def enabled(userId: UserId): IO[AppError, Boolean]
  def setEnabled(userId: UserId, value: Boolean): IO[AppError, Unit]
