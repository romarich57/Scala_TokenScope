package tokenscope.infrastructure.persistence.memory

import tokenscope.application.repository.ProjectRepository
import tokenscope.domain.error.AppError
import tokenscope.domain.model.{Project, ProjectId}
import zio.{IO, Ref, UIO, URLayer, ZLayer}

final class InMemoryProjectRepository(state: Ref[Store]) extends ProjectRepository:
  def list: UIO[List[Project]] =
    state.get.map(_.projects.valuesIterator.toList.sortBy(_.slug))

  def findById(id: ProjectId): UIO[Option[Project]] =
    state.get.map(_.projects.get(id))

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

  private def exists(store: Store, project: Project): Boolean =
    store.projects.contains(project.id) ||
      store.projects.valuesIterator.exists(existing =>
        existing.slug == project.slug || project.localPath.exists(existing.localPath.contains)
      )

  private def add(store: Store, project: Project): Store =
    store.copy(projects = store.projects.updated(project.id, project))

object InMemoryProjectRepository:
  val layer: URLayer[Ref[Store], ProjectRepository] =
    ZLayer.fromFunction((state: Ref[Store]) => new InMemoryProjectRepository(state))
