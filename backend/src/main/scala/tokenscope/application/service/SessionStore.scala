package tokenscope.application.service

import tokenscope.domain.model.UserId
import zio.{Random, Ref, UIO, ULayer, ZLayer}

final class SessionStore(sessions: Ref[Map[String, UserId]]):
  def create(userId: UserId): UIO[String] =
    for
      sessionId <- Random.nextUUID.map(_.toString)
      _         <- sessions.update(_ + (sessionId -> userId))
    yield sessionId

  def get(sessionId: String): UIO[Option[UserId]] =
    sessions.get.map(_.get(sessionId))

  def delete(sessionId: String): UIO[Unit] =
    sessions.update(_ - sessionId)

object SessionStore:
  val layer: ULayer[SessionStore] =
    ZLayer.fromZIO(Ref.make(Map.empty[String, UserId]).map(new SessionStore(_)))