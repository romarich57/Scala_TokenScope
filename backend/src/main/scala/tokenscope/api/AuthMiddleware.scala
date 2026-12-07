package tokenscope.api

import tokenscope.application.service.AuthService
import tokenscope.domain.model.UserId
import zio.ZIO
import zio.http.*

private[api] object AuthMiddleware:
  val cookieName = "tokenscope_session"

  val requireUser: HandlerAspect[AuthService, UserId] =
    HandlerAspect.interceptIncomingHandler {
      Handler.fromFunctionZIO[Request] { req =>
        req.cookie(cookieName).map(_.content) match
          case None =>
            ZIO.fail(ApiErrors.unauthorizedResponse())
          case Some(sessionId) =>
            ZIO
              .serviceWithZIO[AuthService](_.authenticate(sessionId))
              .map(user => (req, user.id))
              .mapError(_ => ApiErrors.unauthorizedResponse("Invalid or expired session"))
      }
    }