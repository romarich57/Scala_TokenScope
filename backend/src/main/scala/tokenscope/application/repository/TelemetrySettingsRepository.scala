package tokenscope.application.repository

import tokenscope.domain.error.AppError
import zio.IO

/** Receiver preference is durable in PostgreSQL and volatile like the memory store. */
trait TelemetrySettingsRepository:
  def enabled: IO[AppError, Boolean]
  def setEnabled(value: Boolean): IO[AppError, Unit]
