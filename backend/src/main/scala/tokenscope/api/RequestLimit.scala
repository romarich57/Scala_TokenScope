package tokenscope.api

import zio.http.*

/** Rejects bodies above 1 MiB with 413 before any decoding (PRD §12). A declared length is checked
  * first; a streamed body is read with a bound, so an oversized upload never fills the memory.
  */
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
