package tokenscope.application.service

import tokenscope.domain.model.UserId
import zio.{Ref, UIO, ULayer, ZLayer}

/** Open sessions, kept in memory only: a restart logs every user out, which is acceptable for this
  * simple authentication. Each change is a single atomic `Ref` update, so concurrent logins and
  * logouts never lose a session.
  */
final class SessionStore(sessions: Ref[Map[String, UserId]]):
  def create(userId: UserId): UIO[String] =
    for
      sessionId <- AuthService.secureUuid.map(_.toString)
      _ <- sessions.update(_ + (sessionId -> userId))
    yield sessionId

  def get(sessionId: String): UIO[Option[UserId]] =
    sessions.get.map(_.get(sessionId))

  def delete(sessionId: String): UIO[Unit] =
    sessions.update(_ - sessionId)

object SessionStore:
  val layer: ULayer[SessionStore] =
    ZLayer.fromZIO(Ref.make(Map.empty[String, UserId]).map(new SessionStore(_)))
