package tokenscope.application.service

import zio.*
import java.util.UUID

final class SessionStore(sessions: Ref[Map[String, UUID]]):
  def create(userId: UUID): UIO[String] =
    for
      sessionId <- Random.nextUUID.map(_.toString)
      _         <- sessions.update(_ + (sessionId -> userId))
    yield sessionId

  def get(sessionId: String): UIO[Option[UUID]] =
    sessions.get.map(_.get(sessionId))

  def delete(sessionId: String): UIO[Unit] =
    sessions.update(_ - sessionId)

object SessionStore:
  val live: ULayer[SessionStore] =
    ZLayer.fromZIO(Ref.make(Map.empty[String, UUID]).map(new SessionStore(_)))