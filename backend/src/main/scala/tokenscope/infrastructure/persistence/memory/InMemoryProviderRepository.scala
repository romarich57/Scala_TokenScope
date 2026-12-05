package tokenscope.infrastructure.persistence.memory

import tokenscope.application.repository.ProviderRepository
import tokenscope.domain.model.{Provider, ProviderId}
import zio.{Ref, UIO, URLayer, ZLayer}

/** Providers in the shared store, unique by ID and slug. They are only created by the catalogue. */
final class InMemoryProviderRepository(state: Ref[Store]) extends ProviderRepository:
  def list: UIO[List[Provider]] =
    state.get.map(_.providers.valuesIterator.toList.sortBy(_.slug))

  def findById(id: ProviderId): UIO[Option[Provider]] =
    state.get.map(_.providers.get(id))

  def findBySlug(slug: String): UIO[Option[Provider]] =
    state.get.map(_.providers.valuesIterator.find(_.slug == slug))

  def insertIfAbsent(provider: Provider): UIO[Boolean] =
    state.modify { store =>
      val exists = store.providers.contains(provider.id) ||
        store.providers.valuesIterator.exists(_.slug == provider.slug)
      if exists then (false, store)
      else (true, store.copy(providers = store.providers.updated(provider.id, provider)))
    }

object InMemoryProviderRepository:
  val layer: URLayer[Ref[Store], ProviderRepository] =
    ZLayer.fromFunction((state: Ref[Store]) => new InMemoryProviderRepository(state))
