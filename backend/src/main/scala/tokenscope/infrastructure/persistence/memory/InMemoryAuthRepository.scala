package tokenscope.infrastructure.persistence.memory

import tokenscope.application.repository.AuthRepository
import tokenscope.domain.error.AppError
import tokenscope.domain.model.{User, UserId}
import zio.{IO, Ref, UIO, URLayer, ZLayer}

final class InMemoryAuthRepository(state: Ref[Store]) extends AuthRepository:
  def create(user: User): IO[AppError, User] =
    StoreWrites.atomic(state) { store =>
      if store.users.valuesIterator.exists(_.username == user.username) then
        Left(AppError.DuplicateUsername(user.username))
      else Right((user, store.copy(users = store.users.updated(user.id, user))))
    }

  def findByUsername(username: String): UIO[Option[User]] =
    state.get.map(_.users.valuesIterator.find(_.username == username))

  def findById(id: UserId): UIO[Option[User]] =
    state.get.map(_.users.get(id))

  def findByTelemetryToken(token: String): UIO[Option[User]] =
    state.get.map(_.users.valuesIterator.find(_.telemetryToken == token))

object InMemoryAuthRepository:
  val layer: URLayer[Ref[Store], AuthRepository] =
    ZLayer.fromFunction(new InMemoryAuthRepository(_))