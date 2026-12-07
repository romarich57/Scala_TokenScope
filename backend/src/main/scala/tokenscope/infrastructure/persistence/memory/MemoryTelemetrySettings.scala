package tokenscope.infrastructure.persistence.memory

import tokenscope.application.repository.TelemetrySettingsRepository
import zio.{Ref, UIO, ULayer, ZLayer}

final class MemoryTelemetrySettings(state: Ref[Boolean]) extends TelemetrySettingsRepository:
  def enabled: UIO[Boolean] = state.get
  def setEnabled(value: Boolean): UIO[Unit] = state.set(value)

object MemoryTelemetrySettings:
  val layer: ULayer[TelemetrySettingsRepository] =
    ZLayer.fromZIO(Ref.make(false).map(new MemoryTelemetrySettings(_)))
