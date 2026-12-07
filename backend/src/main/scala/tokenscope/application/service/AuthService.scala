package tokenscope.application.service

import java.util.UUID
import tokenscope.application.repository.AuthRepository
import tokenscope.domain.error.AppError
import tokenscope.domain.model.{User, UserId, UserProfile}
import zio.{Clock, IO, UIO, URLayer, ZIO, ZLayer}

/** Simple account authentication: a username, a password compared as stored, and an in-memory
  * session. The security level is deliberately basic and fits a local or trusted deployment.
  *
  * Username uniqueness is decided by the repository in one atomic write (unique constraint or a
  * single `Ref` transition): of two concurrent registrations with the same name, exactly one
  * succeeds and the other receives `DuplicateUsername`.
  */
final class AuthService(repo: AuthRepository, sessions: SessionStore):
  import AuthService.*

  def register(username: String, password: String): IO[AppError, UserProfile] =
    val cleanUser = username.trim
    if cleanUser.isEmpty then ZIO.fail(AppError.Validation("username", "Username is required"))
    else if cleanUser.length > maxUsernameLength then
      ZIO.fail(
        AppError.Validation("username", s"Username must be at most $maxUsernameLength characters")
      )
    else if password.isEmpty then ZIO.fail(AppError.Validation("password", "Password is required"))
    else if password.length > maxPasswordLength then
      ZIO.fail(
        AppError.Validation("password", s"Password must be at most $maxPasswordLength characters")
      )
    else
      for
        id <- secureUuid.map(UserId(_))
        token <- secureUuid.map(uuid => s"tok_${uuid.toString.replace("-", "")}")
        now <- Clock.instant
        saved <- repo.create(User(id, cleanUser, password, token, now))
      yield UserProfile.fromUser(saved)

  /** The internal `system` account owns the rows that existed before accounts; nobody logs in as
    * it.
    */
  def login(username: String, password: String): IO[AppError, (String, UserProfile)] =
    for
      maybeUser <- repo.findByUsername(username.trim)
      user <- ZIO
        .fromOption(maybeUser.filter(user => user.id != UserId.system && user.password == password))
        .orElseFail(AppError.Unauthorized("Invalid username or password"))
      sessionId <- sessions.create(user.id)
    yield (sessionId, UserProfile.fromUser(user))

  def logout(sessionId: String): UIO[Unit] =
    sessions.delete(sessionId)

  def authenticate(sessionId: String): IO[AppError, UserProfile] =
    for
      maybeUserId <- sessions.get(sessionId)
      userId <- ZIO.fromOption(maybeUserId).orElseFail(AppError.Unauthorized("Invalid session"))
      profile <- getProfile(userId)
    yield profile

  def getProfile(userId: UserId): IO[AppError, UserProfile] =
    repo
      .findById(userId)
      .someOrFail(AppError.Unauthorized("Unknown user"))
      .map(UserProfile.fromUser)

  /** Entry point for the telemetry receiver: the user owning a telemetry token, if any. */
  def findUserByTelemetryToken(token: String): IO[AppError, Option[UserProfile]] =
    repo
      .findByTelemetryToken(token.trim)
      .map(_.filter(_.id != UserId.system).map(UserProfile.fromUser))

object AuthService:
  // Column sizes of the `users` table (V3 migration).
  private val maxUsernameLength = 100
  private val maxPasswordLength = 255

  /** Session IDs and telemetry tokens act as credentials, so they must be unpredictable.
    * `UUID.randomUUID` draws from `SecureRandom`; ZIO's default `Random` does not, and one observed
    * value would let a user predict the next ones.
    */
  private[service] val secureUuid: UIO[UUID] = ZIO.succeed(UUID.randomUUID())

  val layer: URLayer[AuthRepository & SessionStore, AuthService] =
    ZLayer.fromFunction(new AuthService(_, _))
