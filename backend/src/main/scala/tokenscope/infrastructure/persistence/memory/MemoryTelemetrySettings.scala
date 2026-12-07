package tokenscope.infrastructure.persistence.memory

import tokenscope.application.repository.TelemetrySettingsRepository
import tokenscope.domain.model.UserId
import zio.{Ref, UIO, ULayer, ZLayer}

/** Per-user choices in one `Ref`: each change is a single atomic update. */
final class MemoryTelemetrySettings(state: Ref[Map[UserId, Boolean]])
    extends TelemetrySettingsRepository:
  def enabled(userId: UserId): UIO[Boolean] = state.get.map(_.getOrElse(userId, false))
  def setEnabled(userId: UserId, value: Boolean): UIO[Unit] = state.update(_.updated(userId, value))

object MemoryTelemetrySettings:
  val layer: ULayer[TelemetrySettingsRepository] =
    ZLayer.fromZIO(Ref.make(Map.empty[UserId, Boolean]).map(new MemoryTelemetrySettings(_)))
