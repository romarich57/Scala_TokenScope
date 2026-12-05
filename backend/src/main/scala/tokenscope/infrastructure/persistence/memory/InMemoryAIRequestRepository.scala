package tokenscope.infrastructure.persistence.memory

import tokenscope.application.repository.AIRequestRepository
import tokenscope.domain.error.AppError
import tokenscope.domain.model.*
import zio.{Chunk, IO, Ref, UIO, URLayer, ZLayer}

/** Consumptions stored in the shared `Ref[Store]`. Every write goes through `StoreWrites.atomic`;
  * reads use one `get`, so each result comes from a single consistent snapshot.
  */
final class InMemoryAIRequestRepository(state: Ref[Store]) extends AIRequestRepository:
  // The duplicate check and the insertion are one transition: of two concurrent creations with the
  // same UUID, exactly one succeeds and the other receives DuplicateRequest (PRD test C).
  def create(request: AIRequest): IO[AppError, AIRequest] =
    StoreWrites.atomic(state) { store =>
      if store.requests.contains(request.id) then Left(AppError.DuplicateRequest(request.id))
      else insert(store, request).map(next => (request, next))
    }

  def findById(id: RequestId): UIO[Option[AIRequest]] =
    state.get.map(_.requests.get(id))

  def findViewById(id: RequestId): UIO[Option[RequestView]] =
    state.get.map(store => store.requests.get(id).map(store.view))

  def list(filters: RequestFilters, page: PageRequest): UIO[Page[RequestView]] =
    state.get.map { store =>
      // Page and count come from the same immutable snapshot, including during writes.
      val rows = matching(store, filters).toList
      val items =
        if page.offset >= rows.size then Nil
        else Paging.sortViews(rows, page.sort, page.order).drop(page.offset.toInt).take(page.limit)
      Page(items, rows.size.toLong)
    }

  def findViews(filters: RequestFilters, maxRows: Int): UIO[List[RequestView]] =
    state.get.map(store => matching(store, filters).take(maxRows).toList)

  // Optimistic locking: the write succeeds only if the stored version is still `expectedVersion`.
  // Comparing and replacing in the same transition means that among concurrent updates of version
  // N, one produces N + 1 and every other one receives VersionConflict (PRD test D).
  def update(request: AIRequest, expectedVersion: Long): IO[AppError, AIRequest] =
    StoreWrites.atomic(state) { store =>
      for
        existing <- matchingVersion(store, request.id, expectedVersion)
        // The repository owns the increment; source and creation date survive replacement.
        updated = request.copy(
          version = existing.version + 1,
          source = existing.source,
          createdAt = existing.createdAt
        )
        next <- insert(store, updated)
      yield (updated, next)
    }

  // Same rule as `update`: a deletion and an update of the same version cannot both win (test F).
  def delete(id: RequestId, expectedVersion: Long): IO[AppError, Unit] =
    StoreWrites.atomic(state) { store =>
      matchingVersion(store, id, expectedVersion).map(_ =>
        ((), store.copy(requests = store.requests - id))
      )
    }

  def insertAllIgnoringDuplicates(requests: Chunk[AIRequest]): IO[AppError, Int] =
    StoreWrites.atomic(state) { store =>
      // Publish the entire batch in one step. A foreign key error discards earlier additions, as the
      // PostgreSQL transaction does. Existing IDs, including repeats inside the batch, are skipped:
      // this is what makes the demo load and the local import idempotent.
      requests.foldLeft[Either[AppError, (Int, Store)]](Right((0, store))) { (result, request) =>
        result.flatMap { (count, current) =>
          if current.requests.contains(request.id) then Right((count, current))
          else insert(current, request).map(next => (count + 1, next))
        }
      }
    }

  private def matching(store: Store, filters: RequestFilters): Iterator[RequestView] =
    store.requests.valuesIterator.map(store.view).filter(filters.matches)

  private def matchingVersion(
      store: Store,
      id: RequestId,
      expected: Long
  ): Either[AppError, AIRequest] =
    store.requests.get(id) match
      case None                                           => Left(AppError.RequestNotFound(id))
      case Some(existing) if existing.version != expected =>
        Left(AppError.VersionConflict(id, expected, existing.version))
      case Some(existing) => Right(existing)

  // In-memory equivalent of the PostgreSQL foreign keys.
  private def insert(store: Store, request: AIRequest): Either[AppError, Store] =
    if !store.projects.contains(request.projectId) then
      Left(AppError.ProjectNotFound(request.projectId))
    else if !store.models.contains(request.modelId) then
      Left(AppError.ModelNotFound(request.modelId.value.toString))
    else Right(store.copy(requests = store.requests.updated(request.id, request)))

object InMemoryAIRequestRepository:
  val layer: URLayer[Ref[Store], AIRequestRepository] =
    ZLayer.fromFunction((state: Ref[Store]) => new InMemoryAIRequestRepository(state))
