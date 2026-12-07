package tokenscope.application.repository

import tokenscope.domain.error.AppError
import tokenscope.domain.model.{User, UserId}
import zio.IO

trait AuthRepository:
  def create(user: User): IO[AppError, User]
  def findByUsername(username: String): IO[AppError, Option[User]]
  def findById(id: UserId): IO[AppError, Option[User]]
  def findByTelemetryToken(token: String): IO[AppError, Option[User]]