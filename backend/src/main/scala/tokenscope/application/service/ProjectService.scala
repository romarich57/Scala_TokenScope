package tokenscope.application.service

import tokenscope.application.repository.ProjectRepository
import tokenscope.domain.error.AppError
import tokenscope.domain.model.{Project, ProjectId, UserId}
import tokenscope.domain.validation.ProjectValidation
import zio.{Clock, IO, Random, URLayer, ZIO, ZLayer}

/** Manual project creation. Uniqueness of the slug per user is enforced by the repository,
  * atomically, so two concurrent creations with the same slug for the same user give one project
  * and one `DuplicateProject` error.
  */
final class ProjectService(projects: ProjectRepository):
  def list(userId: UserId): IO[AppError, List[Project]] =
    projects.list(userId)

  def create(
      userId: UserId,
      name: String,
      slug: Option[String],
      description: Option[String]
  ): IO[AppError, Project] =
    for
      valid <- ZIO.fromEither(ProjectValidation.validate(name, slug, description))
      uuid <- Random.nextUUID
      now <- Clock.instant
      project <- projects.create(
        Project(ProjectId(uuid), userId, valid.name, valid.slug, valid.description, None, now)
      )
    yield project

object ProjectService:
  val layer: URLayer[ProjectRepository, ProjectService] = ZLayer.fromFunction(new ProjectService(_))
