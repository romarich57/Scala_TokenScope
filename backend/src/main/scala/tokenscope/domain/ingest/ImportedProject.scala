package tokenscope.domain.ingest

import java.time.Instant
import tokenscope.domain.model.{DeterministicUuid, Project, ProjectId, UserId}
import tokenscope.domain.validation.ProjectValidation

/** Projects created automatically by the local import, one per working directory. */
object ImportedProject:
  private val maxNameLength = 100

  def nameFromPath(path: String): String =
    val last = path.split("[/\\\\]+").lastOption.filterNot(_.isBlank).getOrElse("Local project")
    val name = last.strip()
    if name.codePointCount(0, name.length) <= maxNameLength then name
    else name.substring(0, name.offsetByCodePoints(0, maxNameLength))

  /** The project to insert at the given attempt: attempt 1 uses the plain slug, attempt n adds
    * `-n`. The ID derives from the user and the path, so every attempt and every import by that
    * user target the same project, while two users importing the same directory get distinct
    * projects.
    */
  def candidate(userId: UserId, path: String, name: String, now: Instant, attempt: Int): Project =
    val base =
      Option(ProjectValidation.deriveSlug(name)).filter(_.nonEmpty).getOrElse("local-project")
    val suffix = if attempt == 1 then "" else s"-$attempt"
    val slug = base.take(maxNameLength - suffix.length).stripSuffix("-") + suffix
    Project(
      ProjectId(DeterministicUuid.from(s"local-project:${userId.value}:$path")),
      userId,
      name,
      slug,
      None,
      Some(path),
      now
    )
