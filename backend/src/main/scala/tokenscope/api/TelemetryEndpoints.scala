package tokenscope.api

import java.nio.charset.StandardCharsets.UTF_8
import java.security.MessageDigest
import tokenscope.application.service.TelemetryService
import tokenscope.domain.ingest.TelemetryParser
import zio.*
import zio.http.*
import zio.json.*

/** Internal OTLP/JSON bridge. Credentials are checked before decoding metadata (the shared size limit runs first). */
object TelemetryEndpoints:
  @jsonNoExtraFields
  private final case class Settings(enabled: Boolean) derives JsonDecoder

  def routes(token: Option[String]): Routes[TelemetryService, Nothing] =
    def authorized(request: Request): Boolean = token.exists { secret =>
      request.headers
        .get("Authorization")
        .exists(value =>
          MessageDigest.isEqual(value.getBytes(UTF_8), s"Bearer $secret".getBytes(UTF_8))
        )
    }
    def guarded(request: Request)(
        effect: ZIO[TelemetryService, Nothing, Response]
    ): ZIO[TelemetryService, Nothing, Response] =
      if authorized(request) then effect else ZIO.succeed(ApiErrors.unauthorized)
    Routes(
      Method.GET / "api" / "v1" / "telemetry" / "status" -> handler {
        ZIO
          .serviceWithZIO[TelemetryService](_.status)
          .fold(
            error => ApiErrors.response(error),
            state =>
              Response.json(
                s"""{"enabled":${state.enabled},"lastClaude":${state.lastClaude.toJson},"lastCodex":${state.lastCodex.toJson},"credentialConfigured":${token.isDefined}}"""
              )
          )
      },
      Method.PUT / "api" / "v1" / "telemetry" / "settings" -> handler { (request: Request) =>
        guarded(request) {
          request.body.asString.either.flatMap {
            case Right(raw) =>
              raw.fromJson[Settings] match
                case Left(_)      => ZIO.succeed(ApiErrors.malformedBody)
                case Right(value) =>
                  ZIO
                    .serviceWithZIO[TelemetryService](_.setEnabled(value.enabled))
                    .fold(error => ApiErrors.response(error), _ => Response.json("{}"))
            case Left(_) => ZIO.succeed(ApiErrors.malformedBody)
          }
        }
      },
      Method.POST / "api" / "v1" / "telemetry" / "v1" / "logs" -> handler { (request: Request) =>
        guarded(request) {
          request.body.asString.either.flatMap {
            case Right(raw) =>
              TelemetryParser.parse(raw) match
                case Left(_)        => ZIO.succeed(ApiErrors.malformedBody)
                case Right(records) =>
                  val rejected = records.count(_.isLeft)
                  ZIO
                    .serviceWithZIO[TelemetryService](_.ingestBatch(records.collect {
                      case Right(value) => value
                    }))
                    .fold(
                      error => ApiErrors.response(error),
                      result =>
                        val totalRejected = rejected + result.rejected
                        if totalRejected == 0 then Response.json("{}")
                        else Response.json(s"""{"partialSuccess":{"rejectedLogRecords":"$totalRejected","errorMessage":"Unsupported, incomplete or unresolved metadata rejected"}}""")
                    )
            case Left(_) => ZIO.succeed(ApiErrors.malformedBody)
          }
        }
      },
      Method.GET / "api" / "v1" / "telemetry" / "events" -> handler {
        ZIO.service[TelemetryService].map { service =>
          Response(body =
            Body.fromStreamChunked(
              service.events
                .map(value => Chunk.fromArray(value.getBytes(UTF_8)))
                .flattenChunks
            )
          ).addHeader("Content-Type", "text/event-stream")
            .addHeader("Cache-Control", "no-cache")
            .addHeader("X-Accel-Buffering", "no")
        }
      }
    )
