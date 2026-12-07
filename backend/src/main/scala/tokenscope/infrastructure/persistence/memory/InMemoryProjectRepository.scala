package tokenscope.infrastructure.persistence.memory

import java.time.Instant
import tokenscope.application.repository.{FoundOrCreated, ProjectRepository}
import tokenscope.domain.error.AppError
import tokenscope.domain.ingest.ImportedProject
import tokenscope.domain.model.{Project, ProjectId, UserId}
import zio.{IO, Ref, UIO, URLayer, ZLayer}

/** Projects in the shared store. The ID, the slug and the local path are each unique, as the
  * PostgreSQL constraints require.
  */
final class InMemoryProjectRepository(state: Ref[Store]) extends ProjectRepository:
  def list(userId: UserId): UIO[List[Project]] =
    state.get.map(_.projects.valuesIterator.filter(_.userId == userId).toList.sortBy(_.slug))

  def findById(userId: UserId, id: ProjectId): UIO[Option[Project]] =
    state.get.map(_.projects.get(id).filter(_.userId == userId))

  def create(project: Project): IO[AppError, Project] =
    StoreWrites.atomic(state) { store =>
      if exists(store, project) then Left(AppError.DuplicateProject(project.slug))
      else Right((project, add(store, project)))
    }

  def insertIfAbsent(project: Project): UIO[Boolean] =
    state.modify { store =>
      if exists(store, project) then (false, store)
      else (true, add(store, project))
    }

  // Lookup, slug allocation and insertion form one transition: 50 concurrent imports of the same
  // working directory create a single project and all receive its ID (PRD test H). The exceptions
  // below would signal a broken invariant (UUID v5 collision), not an expected error.
  def findOrCreateByPath(
      userId: UserId,
      path: String,
      name: String,
      now: Instant
  ): UIO[FoundOrCreated[Project]] =
    state.modify { store =>
      // Recompute the slug on every Ref retry from the same snapshot used for insertion.
      store.projects.valuesIterator.find(p =>
        p.userId == userId && p.localPath.contains(path)
      ) match
        case Some(existing) => (FoundOrCreated(existing, false), store)
        case None           =>
          val slugs = store.projects.valuesIterator.filter(_.userId == userId).map(_.slug).toSet
          val project = Iterator
            .from(1)
            .map(ImportedProject.candidate(userId, path, name, now, _))
            .find(candidate => !slugs.contains(candidate.slug))
            .getOrElse(throw IllegalStateException("Could not allocate a project slug"))
          if store.projects.contains(project.id) then
            throw IllegalStateException("Project UUID collision")
          (FoundOrCreated(project, true), add(store, project))
    }

  private def exists(store: Store, project: Project): Boolean =
    store.projects.contains(project.id) ||
      store.projects.valuesIterator.exists(existing =>
        existing.userId == project.userId &&
          (existing.slug == project.slug || project.localPath.exists(existing.localPath.contains))
      )

  private def add(store: Store, project: Project): Store =
    store.copy(projects = store.projects.updated(project.id, project))

object InMemoryProjectRepository:
  val layer: URLayer[Ref[Store], ProjectRepository] =
    ZLayer.fromFunction(new InMemoryProjectRepository(_))
