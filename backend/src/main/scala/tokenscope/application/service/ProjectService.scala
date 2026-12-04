package tokenscope.application.service

import tokenscope.application.repository.ProjectRepository
import tokenscope.domain.error.AppError
import tokenscope.domain.model.{Project, ProjectId}
import tokenscope.domain.validation.ProjectValidation
import zio.{Clock, IO, Random, URLayer, ZIO, ZLayer}

final class ProjectService(projects: ProjectRepository):
  def list: IO[AppError, List[Project]] = projects.list

  def create(
      name: String,
      slug: Option[String],
      description: Option[String]
  ): IO[AppError, Project] =
    for
      valid <- ZIO.fromEither(ProjectValidation.validate(name, slug, description))
      uuid <- Random.nextUUID
      now <- Clock.instant
      project <- projects.create(
        Project(ProjectId(uuid), valid.name, valid.slug, valid.description, None, now)
      )
    yield project

object ProjectService:
  val layer: URLayer[ProjectRepository, ProjectService] = ZLayer.fromFunction(new ProjectService(_))
