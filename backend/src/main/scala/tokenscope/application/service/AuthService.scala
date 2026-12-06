package tokenscope.application.service

import tokenscope.application.repository.AuthRepository
import tokenscope.domain.error.DomainError
import tokenscope.domain.model.{User, UserProfile}
import zio.*
import java.util.UUID

final class AuthService(repo: AuthRepository, sessions: SessionStore):

  def register(username: String, password: String): IO[DomainError, UserProfile] =
    val cleanUser = username.trim
    if cleanUser.isEmpty || password.isEmpty then
      ZIO.fail(DomainError.Validation("Identifiant et mot de passe requis"))
    else
      for
        id    <- Random.nextUUID
        token <- Random.nextUUID.map(u => s"tok_${u.toString.replace("-", "")}")
        now   <- Clock.instant
        user   = User(id, cleanUser, password, token, now)
        saved <- repo.create(user)
      yield UserProfile.fromUser(saved)

  def login(username: String, password: String): IO[DomainError, (String, UserProfile)] =
    for
      maybeUser <- repo.findByUsername(username.trim)
      user <- ZIO
                .fromOption(maybeUser.filter(_.password == password))
                .orElseFail(DomainError.Unauthorized("Identifiant ou mot de passe invalide"))
      sessionId <- sessions.create(user.id)
    yield (sessionId, UserProfile.fromUser(user))

  def logout(sessionId: String): UIO[Unit] =
    sessions.delete(sessionId)

  def authenticate(sessionId: String): IO[DomainError, UserProfile] =
    for
      maybeUserId <- sessions.get(sessionId)
      userId      <- ZIO.fromOption(maybeUserId).orElseFail(DomainError.Unauthorized("Session invalide"))
      maybeUser   <- repo.findById(userId)
      user        <- ZIO.fromOption(maybeUser).orElseFail(DomainError.Unauthorized("Utilisateur introuvable"))
    yield UserProfile.fromUser(user)

  /** Exposé pour le module de réception de télémétrie */
  def findUserByTelemetryToken(token: String): IO[DomainError, Option[UserProfile]] =
    repo.findByTelemetryToken(token.trim).map(_.map(UserProfile.fromUser))