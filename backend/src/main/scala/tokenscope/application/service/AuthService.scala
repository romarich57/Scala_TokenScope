package tokenscope.application.service

import tokenscope.application.repository.AuthRepository
import tokenscope.domain.error.AppError
import tokenscope.domain.model.{User, UserId, UserProfile}
import zio.{Clock, IO, Random, UIO, URLayer, ZIO, ZLayer}

final class AuthService(repo: AuthRepository, sessions: SessionStore):

  def register(username: String, password: String): IO[AppError, UserProfile] =
    val cleanUser = username.trim
    if cleanUser.isEmpty then
      ZIO.fail(AppError.Validation("username", "Identifiant requis"))
    else if password.isEmpty then
      ZIO.fail(AppError.Validation("password", "Mot de passe requis"))
    else
      for
        id    <- Random.nextUUID.map(UserId(_))
        token <- Random.nextUUID.map(u => s"tok_${u.toString.replace("-", "")}")
        now   <- Clock.instant
        user   = User(id, cleanUser, password, token, now)
        saved <- repo.create(user)
      yield UserProfile.fromUser(saved)

  def login(username: String, password: String): IO[AppError, (String, UserProfile)] =
    for
      maybeUser <- repo.findByUsername(username.trim)
      user <- ZIO
                .fromOption(maybeUser.filter(_.password == password))
                .orElseFail(AppError.Unauthorized("Identifiant ou mot de passe invalide"))
      sessionId <- sessions.create(user.id)
    yield (sessionId, UserProfile.fromUser(user))

  def logout(sessionId: String): UIO[Unit] =
    sessions.delete(sessionId)

  def authenticate(sessionId: String): IO[AppError, UserProfile] =
    for
      maybeUserId <- sessions.get(sessionId)
      userId      <- ZIO.fromOption(maybeUserId).orElseFail(AppError.Unauthorized("Session invalide"))
      profile     <- getProfile(userId)
    yield profile

  def getProfile(userId: UserId): IO[AppError, UserProfile] =
    for
      maybeUser <- repo.findById(userId)
      user      <- ZIO.fromOption(maybeUser).orElseFail(AppError.Unauthorized("Utilisateur introuvable"))
    yield UserProfile.fromUser(user)

  /** Exposé pour le module de réception de télémétrie. */
  def findUserByTelemetryToken(token: String): IO[AppError, Option[UserProfile]] =
    repo.findByTelemetryToken(token.trim).map(_.map(UserProfile.fromUser))

object AuthService:
  val layer: URLayer[AuthRepository & SessionStore, AuthService] =
    ZLayer.fromFunction(new AuthService(_, _))