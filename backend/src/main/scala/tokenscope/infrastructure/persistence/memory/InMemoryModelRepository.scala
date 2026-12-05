package tokenscope.infrastructure.persistence.memory

import java.time.Instant
import tokenscope.application.repository.{FoundOrCreated, ModelRepository}
import tokenscope.domain.error.AppError
import tokenscope.domain.ingest.ImportedModel
import tokenscope.domain.model.{Model, ModelId, ModelPricing, ProviderId}
import zio.{IO, Ref, UIO, URLayer, ZLayer}

/** Models in the shared store, unique by ID and by (provider, technical identifier). */
final class InMemoryModelRepository(state: Ref[Store]) extends ModelRepository:
  def list(providerId: Option[ProviderId]): UIO[List[Model]] =
    state.get.map(
      _.models.valuesIterator
        .filter(model => providerId.forall(_ == model.providerId))
        .toList
        // String order of the canonical UUID text matches PostgreSQL's byte order of UUIDs.
        .sortBy(model => (model.modelIdentifier, model.id.value.toString))
    )

  def findById(id: ModelId): UIO[Option[Model]] =
    state.get.map(_.models.get(id))

  def findByIdentifier(providerId: ProviderId, identifier: String): UIO[Option[Model]] =
    state.get.map(
      _.models.valuesIterator.find(model =>
        model.providerId == providerId && model.modelIdentifier == identifier
      )
    )

  def create(model: Model): IO[AppError, Model] =
    StoreWrites.atomic(state) { store =>
      if exists(store, model) then
        Left(AppError.DuplicateModel(model.providerId, model.modelIdentifier))
      else add(store, model).map(next => (model, next))
    }

  def updatePricing(
      id: ModelId,
      pricing: Option[ModelPricing],
      updatedAt: Instant
  ): IO[AppError, Model] =
    StoreWrites.atomic(state) { store =>
      store.models.get(id).toRight(AppError.ModelNotFound(id.value.toString)).map { existing =>
        val model = existing.copy(pricing = pricing, updatedAt = updatedAt)
        (model, store.copy(models = store.models.updated(id, model)))
      }
    }

  def insertIfAbsent(model: Model): IO[AppError, Boolean] =
    StoreWrites.atomic(state) { store =>
      if exists(store, model) then Right((false, store))
      else add(store, model).map(next => (true, next))
    }

  // One transition, so concurrent imports discover a new model once. An existing model, including a
  // catalogue entry, is returned unchanged: its configured prices are never reset.
  def findOrCreate(
      providerId: ProviderId,
      identifier: String,
      now: Instant
  ): IO[AppError, FoundOrCreated[Model]] =
    StoreWrites.atomic(state) { store =>
      store.models.valuesIterator.find(row =>
        row.providerId == providerId && row.modelIdentifier == identifier
      ) match
        case Some(existing) => Right((FoundOrCreated(existing, false), store))
        case None           =>
          val candidate = ImportedModel.candidate(providerId, identifier, now)
          if store.models.contains(candidate.id) then
            throw IllegalStateException("Model UUID collision")
          add(store, candidate).map(next => (FoundOrCreated(candidate, true), next))
    }

  private def exists(store: Store, model: Model): Boolean =
    store.models.contains(model.id) || store.models.valuesIterator.exists(existing =>
      existing.providerId == model.providerId && existing.modelIdentifier == model.modelIdentifier
    )

  private def add(store: Store, model: Model): Either[AppError, Store] =
    Either.cond(
      store.providers.contains(model.providerId),
      store.copy(models = store.models.updated(model.id, model)),
      AppError.ProviderNotFound(model.providerId.value.toString)
    )

object InMemoryModelRepository:
  val layer: URLayer[Ref[Store], ModelRepository] =
    ZLayer.fromFunction((state: Ref[Store]) => new InMemoryModelRepository(state))
