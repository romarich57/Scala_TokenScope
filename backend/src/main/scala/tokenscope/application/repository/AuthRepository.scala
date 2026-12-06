package tokenscope.application.repository

import tokenscope.domain.error.DomainError
import tokenscope.domain.model.User
import zio.IO
import java.util.UUID

trait AuthRepository:
  def create(user: User): IO[DomainError, User]
  def findByUsername(username: String): IO[DomainError, Option[User]]
  def findById(id: UUID): IO[DomainError, Option[User]]
  def findByTelemetryToken(token: String): IO[DomainError, Option[User]]