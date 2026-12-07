package tokenscope.api

import java.nio.charset.StandardCharsets.UTF_8
import tokenscope.application.service.{AuthService, TelemetryService}
import tokenscope.domain.ingest.TelemetryParser
import tokenscope.domain.model.UserId
import zio.*
import zio.http.*
import zio.json.*

/** Telemetry routes. They stay explicit ZIO HTTP handlers because OTLP/JSON partial success and the
  * SSE stream do not fit a finite typed body; `TelemetryContract` documents them in OpenAPI.
  */
object TelemetryEndpoints:
  @jsonNoExtraFields
  private final case class Settings(enabled: Boolean) derives JsonDecoder

  /** OTLP/JSON logs relayed by the Collector. The bearer is the user's personal telemetry token,
    * checked before the body is decoded (the shared 1 MiB limit applies first).
    */
  val publicRoutes: Routes[TelemetryService & AuthService, Nothing] = Routes(
    Method.POST / "api" / "v1" / "telemetry" / "v1" / "logs" -> handler { (request: Request) =>
      bearer(request) match
        case None        => ZIO.succeed(ApiErrors.unauthorizedResponse("Telemetry token required"))
        case Some(token) =>
          ZIO
            .serviceWithZIO[AuthService](_.findUserByTelemetryToken(token))
            .foldZIO(
              error => ZIO.succeed(ApiErrors.response(error)),
              {
                case None => ZIO.succeed(ApiErrors.unauthorizedResponse("Unknown telemetry token"))
                case Some(user) => receive(user.id, request)
              }
            )
    }
  )

  /** Status, on/off switch and notifications of the signed-in user (session cookie). */
  val protectedRoutes: Routes[TelemetryService & UserId, Nothing] = Routes(
    Method.GET / "api" / "v1" / "telemetry" / "status" -> handler {
      withUser(userId =>
        ZIO
          .serviceWithZIO[TelemetryService](_.status(userId))
          .fold(
            ApiErrors.response,
            state =>
              Response.json(
                s"""{"enabled":${state.enabled},"lastClaude":${state.lastClaude.toJson},"lastCodex":${state.lastCodex.toJson}}"""
              )
          )
      )
    },
    Method.PUT / "api" / "v1" / "telemetry" / "settings" -> handler { (request: Request) =>
      withUser(userId =>
        request.body.asString.either.flatMap {
          case Right(raw) =>
            raw.fromJson[Settings] match
              case Left(_)      => ZIO.succeed(ApiErrors.malformedBody)
              case Right(value) =>
                ZIO
                  .serviceWithZIO[TelemetryService](_.setEnabled(userId, value.enabled))
                  .fold(ApiErrors.response, _ => Response.json("{}"))
          case Left(_) => ZIO.succeed(ApiErrors.malformedBody)
        }
      )
    },
    Method.GET / "api" / "v1" / "telemetry" / "events" -> handler {
      withUser(userId =>
        ZIO.serviceWith[TelemetryService] { service =>
          Response(body =
            Body.fromStreamChunked(
              service
                .events(userId)
                .map(value => Chunk.fromArray(value.getBytes(UTF_8)))
                .flattenChunks
            )
          ).addHeader("Content-Type", "text/event-stream")
            .addHeader("Cache-Control", "no-cache")
            .addHeader("X-Accel-Buffering", "no")
        }
      )
    }
  )

  private def receive(userId: UserId, request: Request): URIO[TelemetryService, Response] =
    request.body.asString.either.flatMap {
      case Left(_)    => ZIO.succeed(ApiErrors.malformedBody)
      case Right(raw) =>
        TelemetryParser.parse(raw) match
          case Left(_)        => ZIO.succeed(ApiErrors.malformedBody)
          case Right(records) =>
            val unparsed = records.count(_.isLeft)
            ZIO
              .serviceWithZIO[TelemetryService](
                _.ingestBatch(userId, records.collect { case Right(value) => value })
              )
              .fold(
                ApiErrors.response,
                result =>
                  // OTLP partial success: permanent rejections are reported, never retried.
                  val rejected = unparsed + result.rejected
                  if rejected == 0 then Response.json("{}")
                  else
                    Response.json(
                      s"""{"partialSuccess":{"rejectedLogRecords":"$rejected","errorMessage":"Unsupported, incomplete or unresolved metadata rejected"}}"""
                    )
              )
    }

  private def bearer(request: Request): Option[String] =
    request.headers
      .get("Authorization")
      .map(_.trim)
      .filter(_.regionMatches(true, 0, "Bearer ", 0, 7))
      .map(_.drop(7).trim)
      .filter(_.nonEmpty)

  private def withUser[R](
      effect: UserId => URIO[R, Response]
  ): URIO[R & UserId, Response] =
    ZIO.serviceWithZIO[UserId](effect)
