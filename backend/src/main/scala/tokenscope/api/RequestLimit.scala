package tokenscope.api

import zio.http.*

private[api] object RequestLimit:
  val maxBytes: Int = 1024 * 1024

  def apply[R](
      handler: Handler[R, Response, Request, Response]
  ): Handler[R, Response, Request, Response] =
    Handler.fromFunctionHandler { (request: Request) =>
      val body = request.body
      val declared = request.header(Header.ContentLength).map(_.length)
      if declared.exists(_ > maxBytes) || body.knownContentLength.exists(_ > maxBytes) then
        Handler.succeed(ApiErrors.oversized)
      else if body.isComplete && body.knownContentLength.exists(_ <= maxBytes) then handler
      else
        // Chunked bodies have no trustworthy length header. Collect at most one byte past the cap.
        Handler.fromZIO(body.asStream.take(maxBytes.toLong + 1).runCollect.either).flatMap {
          case Left(_)                               => Handler.succeed(ApiErrors.malformedBody)
          case Right(bytes) if bytes.size > maxBytes => Handler.succeed(ApiErrors.oversized)
          case Right(bytes)                          =>
            val bounded = body.contentType.fold(Body.fromChunk(bytes))(Body.fromChunk(bytes, _))
            handler.contramap[Request](_.copy(body = bounded))
        }
    }
