package tokenscope.api

import java.nio.file.Path
import tokenscope.AppLayers
import tokenscope.application.catalog.CatalogSeeder
import tokenscope.application.service.AuthService
import tokenscope.domain.error.AppError
import tokenscope.infrastructure.config.ImportConfig
import tokenscope.infrastructure.ingest.LocalSessionScanner
import zio.{Scope, Task, ZIO, ZLayer}
import zio.http.*
import zio.json.*
import zio.json.ast.Json

private[api] object ApiTestSupport:
  val memory =
    (ZLayer.succeed(ImportConfig.defaults(Path.of("target", "missing-import-fixture"))) >>>
      LocalSessionScanner.layer) >>> AppLayers.memory
  val prefix = "/api/v1"
  val allowedOrigin = "http://localhost:5173"
  val defaultUsername = "test-user"
  val defaultPassword = "password123"

  val api: Routes[ApiRoutes.Services, Nothing] =
    ApiRoutes.routes("memory", ZIO.succeed(true), Set(allowedOrigin))

  final case class Reply(status: Status, body: String, headers: Headers):
    def json(path: String*): Option[Json] =
      path.foldLeft(body.fromJson[Json].toOption) { (value, key) =>
        value.flatMap {
          case Json.Obj(fields) => fields.collectFirst { case (`key`, node) => node }
          case _                => None
        }
      }

    def text(path: String*): Option[String] = json(path*).collect { case Json.Str(value) => value }

    def error(code: String, field: Option[String] = None): Boolean =
      text("error", "code").contains(code) && text("error", "message").exists(_.nonEmpty) &&
        json("error", "details").exists {
          case Json.Obj(_) =>
            field.forall(expected => text("error", "details", "field").contains(expected))
          case _ => false
        }

    def sessionToken: Option[String] =
      headers
        .get("set-cookie")
        .flatMap { raw =>
          raw
            .split(";")
            .map(_.trim)
            .collectFirst {
              case part if part.startsWith("tokenscope_session=") =>
                part.stripPrefix("tokenscope_session=")
            }
        }

  def sessionCookie(token: String): Headers =
    Headers("cookie", s"tokenscope_session=$token")

  def defaultToken: ZIO[AuthService, Throwable, String] =
    ZIO
      .serviceWithZIO[AuthService] { auth =>
        auth.register(defaultUsername, defaultPassword).ignore *>
          auth.login(defaultUsername, defaultPassword).map(_._1)
      }
      .mapError(err => IllegalStateException(s"Default auth failed: $err"))

  def call(
      path: String,
      method: Method = Method.GET,
      json: String = "",
      headers: Headers = Headers.empty,
      routes: Routes[ApiRoutes.Services, Nothing] = api,
      auth: Boolean = true
  ): ZIO[ApiRoutes.Services & Scope, Throwable, Reply] =
    for
      url <- toUrl(path)
      effectiveHeaders <-
        if auth && headers.get("cookie").isEmpty then
          defaultToken.map(token => headers ++ sessionCookie(token))
        else ZIO.succeed(headers)
      body =
        if json.isEmpty then Body.empty
        else Body.fromString(json).contentType(MediaType.application.json)
      reply <- run(
        Request(method = method, url = url, headers = effectiveHeaders, body = body),
        routes
      )
    yield reply

  def toUrl(path: String): Task[URL] =
    ZIO.fromEither(URL.decode(path)).mapError(e => IllegalArgumentException(e.getMessage))

  def run(
      request: Request,
      routes: Routes[ApiRoutes.Services, Nothing] = api
  ): ZIO[ApiRoutes.Services & Scope, Throwable, Reply] =
    routes
      .runZIO(request)
      .flatMap(response => response.body.asString.map(Reply(response.status, _, response.headers)))

  def seed[R, E, A](effect: ZIO[AppLayers.Live & R, E, A]): ZIO[R & Scope, E | AppError, A] =
    (CatalogSeeder.seed *> effect).provideSomeLayer[R & Scope](memory)

  def project(
      name: String,
      headers: Headers = Headers.empty
  ): ZIO[ApiRoutes.Services & Scope, Throwable, String] =
    call(s"$prefix/projects", Method.POST, s"""{"name":"$name"}""", headers = headers).flatMap(
      reply =>
        ZIO
          .fromOption(reply.text("id"))
          .orElseFail(IllegalStateException(s"Project creation failed: ${reply.body}"))
    )
