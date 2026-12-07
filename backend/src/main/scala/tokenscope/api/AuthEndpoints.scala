package tokenscope.api

import tokenscope.api.dto.{AuthCredentialsBody, UserResponse}
import tokenscope.application.service.AuthService
import tokenscope.domain.model.UserId
import zio.{Duration, ZIO}
import zio.http.*
import zio.http.codec.{Doc, HeaderCodec, StatusCodec}
import zio.http.endpoint.Endpoint
import ApiWire.{json, prefix}

object AuthEndpoints:
  private val path = prefix / "auth"

  private[api] val register = ApiErrors.endpoint(
    Endpoint(RoutePattern.POST / path / "register")
      .in[AuthCredentialsBody](json)
      .out[UserResponse](Status.Created, json)
      ?? Doc.p("Create a new user account."),
    Status.BadRequest,
    Status.Conflict,
    Status.RequestEntityTooLarge
  )

  private[api] val login = ApiErrors.endpoint(
    Endpoint(RoutePattern.POST / path / "login")
      .in[AuthCredentialsBody](json)
      .out[UserResponse](json)
      .outHeader(HeaderCodec.setCookie)
      ?? Doc.p("Authenticate and receive an HttpOnly session cookie."),
    Status.BadRequest,
    Status.Unauthorized,
    Status.RequestEntityTooLarge
  )

  private[api] val logout = ApiErrors.endpoint(
    Endpoint(RoutePattern.POST / path / "logout")
      .outCodec(StatusCodec.status(Status.NoContent))
      .outHeader(HeaderCodec.setCookie)
      ?? Doc.p("Invalidate the current session and clear the session cookie."),
    Status.Unauthorized
  )

  private[api] val me = ApiErrors.endpoint(
    Endpoint(RoutePattern.GET / path / "me")
      .out[UserResponse](json)
      ?? Doc.p("Return the authenticated user and telemetry token."),
    Status.Unauthorized
  )

  val publicRoutes: Routes[AuthService, Nothing] = Routes(
    register.implement(body =>
      ApiErrors.map(
        ZIO
          .serviceWithZIO[AuthService](_.register(body.username, body.password))
          .map(UserResponse.from)
      )
    ),
    login.implement(body =>
      ApiErrors.map(
        ZIO
          .serviceWithZIO[AuthService](_.login(body.username, body.password))
          .map { case (sessionId, profile) =>
            val cookie = Cookie.Response(
              name = AuthMiddleware.cookieName,
              content = sessionId,
              path = Some(Path.root),
              isHttpOnly = true,
              sameSite = Some(Cookie.SameSite.Lax)
            )
            (UserResponse.from(profile), Header.SetCookie(cookie))
          }
      )
    )
  )

  val protectedRoutes: Routes[AuthService & UserId, Nothing] = Routes(
    logout.implementHandler {
      Handler.fromFunctionZIO[Request] { req =>
        val maybeSession = req.cookie(AuthMiddleware.cookieName).map(_.content)
        val expiredCookie = Cookie.Response(
          name = AuthMiddleware.cookieName,
          content = "",
          path = Some(Path.root),
          maxAge = Some(Duration.Zero),
          isHttpOnly = true,
          sameSite = Some(Cookie.SameSite.Lax)
        )
        ZIO
          .foreachDiscard(maybeSession)(sid => ZIO.serviceWithZIO[AuthService](_.logout(sid)))
          .as(
            Response(status = Status.NoContent)
              .addHeader(Header.SetCookie(expiredCookie))
          )
      }
    },
    me.implement(_ =>
      ApiErrors.map(
        for
          userId  <- ZIO.service[UserId]
          profile <- ZIO.serviceWithZIO[AuthService](_.getProfile(userId))
        yield UserResponse.from(profile)
      )
    )
  )