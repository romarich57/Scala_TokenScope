package tokenscope.application.repository

import java.time.Instant
import tokenscope.domain.error.AppError
import tokenscope.domain.model.{Model, ModelId, ModelPricing, ProviderId}
import zio.IO

/** Storage of models, unique by ID and by (provider, technical identifier). */
trait ModelRepository:
  def list(providerId: Option[ProviderId]): IO[AppError, List[Model]]
  def findById(id: ModelId): IO[AppError, Option[Model]]
  def findByIdentifier(providerId: ProviderId, identifier: String): IO[AppError, Option[Model]]
  def create(model: Model): IO[AppError, Model]
  def updatePricing(
      id: ModelId,
      pricing: Option[ModelPricing],
      updatedAt: Instant
  ): IO[AppError, Model]

  /** `true` if inserted, `false` if the ID or identifier already exists; never overwrites. */
  def insertIfAbsent(model: Model): IO[AppError, Boolean]

  /** Atomic lookup-or-insert used by the local import. A created model has unknown prices. */
  def findOrCreate(
      providerId: ProviderId,
      identifier: String,
      now: Instant
  ): IO[AppError, FoundOrCreated[Model]]
