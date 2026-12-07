package tokenscope.api.dto

import tokenscope.domain.model.UserProfile
import zio.schema.{Schema, derived}

final case class AuthCredentialsBody(username: String, password: String) derives Schema

final case class UserResponse(id: String, username: String, telemetryToken: String) derives Schema

object UserResponse:
  def from(profile: UserProfile): UserResponse =
    UserResponse(
      id = profile.id.value.toString,
      username = profile.username,
      telemetryToken = profile.telemetryToken
    )