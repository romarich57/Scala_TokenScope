package tokenscope.domain.model

import java.time.Instant

final case class Project(
    id: ProjectId,
    name: String,
    slug: String,
    description: Option[String],
    localPath: Option[String],
    createdAt: Instant
)
