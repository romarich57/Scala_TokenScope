package tokenscope.application.repository

import java.time.Instant
import tokenscope.domain.error.AppError
import tokenscope.domain.model.{Project, ProjectId, UserId}
import zio.IO

/** Storage of projects, unique per user by ID, slug and local path. Projects are never deleted,
  * which lets services check that a project exists before an atomic write that references it.
  */
trait ProjectRepository:
  def list(userId: UserId): IO[AppError, List[Project]]
  def findById(userId: UserId, id: ProjectId): IO[AppError, Option[Project]]
  def create(project: Project): IO[AppError, Project]

  /** `true` if inserted, `false` if the ID, slug or local path already exists; never overwrites. */
  def insertIfAbsent(project: Project): IO[AppError, Boolean]

  /** Atomic lookup-or-insert by working directory for a user, used by the local import. A new
    * project's slug gets a `-2`, `-3`... suffix if needed, chosen in the same atomic operation.
    */
  def findOrCreateByPath(
      userId: UserId,
      path: String,
      name: String,
      now: Instant
  ): IO[AppError, FoundOrCreated[Project]]
