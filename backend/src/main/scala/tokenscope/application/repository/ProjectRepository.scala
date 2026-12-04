package tokenscope.application.repository

import java.time.Instant
import tokenscope.domain.error.AppError
import tokenscope.domain.model.{Project, ProjectId}
import zio.IO

trait ProjectRepository:
  def list: IO[AppError, List[Project]]
  def findById(id: ProjectId): IO[AppError, Option[Project]]
  def create(project: Project): IO[AppError, Project]
  def insertIfAbsent(project: Project): IO[AppError, Boolean]
  def findOrCreateByPath(
      path: String,
      name: String,
      now: Instant
  ): IO[AppError, FoundOrCreated[Project]]
