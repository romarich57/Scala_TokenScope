package tokenscope.domain.model

import java.time.Instant
import java.util.UUID

final case class User(
    id: UUID,
    username: String,
    password: String,
    telemetryToken: String,
    createdAt: Instant
)

final case class UserProfile(
    id: UUID,
    username: String,
    telemetryToken: String
)

object UserProfile:
  def fromUser(user: User): UserProfile =
    UserProfile(user.id, user.username, user.telemetryToken)