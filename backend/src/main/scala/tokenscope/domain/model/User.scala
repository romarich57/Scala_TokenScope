package tokenscope.domain.model

import java.time.Instant
import java.util.UUID

final case class UserId(value: UUID)

final case class User(
    id: UserId,
    username: String,
    password: String,
    telemetryToken: String,
    createdAt: Instant
)

final case class UserProfile(
    id: UserId,
    username: String,
    telemetryToken: String
)

object UserProfile:
  def fromUser(user: User): UserProfile =
    UserProfile(user.id, user.username, user.telemetryToken)