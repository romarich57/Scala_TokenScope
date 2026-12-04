package tokenscope.api

import tokenscope.AppLayers
import tokenscope.application.repository.ProviderRepository
import tokenscope.application.service.ProviderService
import tokenscope.domain.error.AppError
import tokenscope.domain.model.{Provider, ProviderId}
import zio.{Chunk, IO, ZIO, ZLayer}
import zio.http.*
import zio.stream.ZStream
import zio.test.*
import ApiTestSupport.*

object ApiBoundarySpec extends ZIOSpecDefault:
  def spec = suite("HTTP boundaries")(
    test("serves liveness, readiness, Swagger and one generated OpenAPI contract") {
      val downRoutes = ApiRoutes.routes("postgres", ZIO.succeed(false), Set.empty)
      seed {
        for
          health <- call("/health")
          ready <- call("/health/ready")
          down <- call("/health/ready", routes = downRoutes)
          docs <- call("/docs")
          spec <- call("/openapi.json")
          missing <- call("/not-found")
        yield assertTrue(
          health.status == Status.Ok,
          health.text("status").contains("UP"),
          ready.status == Status.Ok,
          ready.text("storage").contains("memory"),
          down.status == Status.ServiceUnavailable,
          down.text("status").contains("DOWN"),
          docs.status == Status.Ok,
          docs.body.contains("SwaggerUIBundle"),
          docs.body.contains("/openapi.json"),
          spec.status == Status.Ok,
          spec.json("paths", "/health/ready", "get", "responses", "503").isDefined,
          spec.json("paths", s"$prefix/requests/{id}", "put", "responses", "409").isDefined,
          spec
            .json(
              "paths",
              s"$prefix/requests/export/csv",
              "get",
              "responses",
              "200",
              "content",
              "text/csv"
            )
            .isDefined,
          spec.json("paths", s"$prefix/stats/top", "get").isDefined,
          spec.json("paths", s"$prefix/demo/load", "post").isDefined,
          missing.status == Status.NotFound
        )
      }
    },
    test("rejects known-length and chunked request bodies above one MiB") {
      val tooLong = Chunk.fill[Byte](RequestLimit.maxBytes + 1)(32.toByte)
      val path = s"$prefix/projects"
      seed {
        for
          url <- toUrl(path)
          initial <- call(path, Method.POST, """{"name":"Normal"}""")
          buffered <- ApiTestSupport.run(
            Request.post(url, Body.fromChunk(tooLong, MediaType.application.json))
          )
          streamed <- ApiTestSupport.run(
            Request.post(
              url,
              Body
                .fromStreamChunked(ZStream.fromChunk(tooLong))
                .contentType(MediaType.application.json)
            )
          )
        yield assertTrue(
          initial.status == Status.Created,
          buffered.status == Status.RequestEntityTooLarge,
          buffered.error("REQUEST_TOO_LARGE"),
          streamed.status == Status.RequestEntityTooLarge,
          streamed.error("REQUEST_TOO_LARGE")
        )
      }
    },
    test("advertises CORS access only to configured origins on preflight and regular requests") {
      val allowed = Headers("origin", allowedOrigin)
      val denied = Headers("origin", "https://not-allowed.example")
      val preflight = Headers("access-control-request-method", "POST")
      seed {
        for
          allowedGet <- call("/health", headers = allowed)
          deniedGet <- call("/health", headers = denied)
          options <- call(s"$prefix/projects", Method.OPTIONS, headers = allowed ++ preflight)
          deniedOptions <- call(s"$prefix/projects", Method.OPTIONS, headers = denied ++ preflight)
        yield assertTrue(
          allowedGet.headers.get("access-control-allow-origin").contains(allowedOrigin),
          deniedGet.headers.get("access-control-allow-origin").isEmpty,
          options.headers.get("access-control-allow-origin").contains(allowedOrigin),
          deniedOptions.headers.get("access-control-allow-origin").isEmpty
        )
      }
    },
    test("preserves storage and defect statuses without returning their internal details") {
      val detail = "internal diagnostic marker"
      val repository = new ProviderRepository:
        def list: IO[AppError, List[Provider]] = ZIO.fail(AppError.StorageUnavailable(detail))
        def findById(id: ProviderId): IO[AppError, Option[Provider]] = ZIO.dieMessage(detail)
        def findBySlug(slug: String): IO[AppError, Option[Provider]] = ZIO.dieMessage(detail)
        def insertIfAbsent(provider: Provider): IO[AppError, Boolean] = ZIO.dieMessage(detail)
      val defectiveService = new ProviderService(new ProviderRepository:
        export repository.{findById, findBySlug, insertIfAbsent}
        def list: IO[AppError, List[Provider]] = ZIO.dieMessage(detail))
      val path = s"$prefix/providers"
      val storage = ZLayer.succeed(new ProviderService(repository))
      val defects = ZLayer.succeed(defectiveService)
      for
        unavailable <- call(path).provideSomeLayer[zio.Scope](AppLayers.memory ++ storage)
        unexpected <- call(path).provideSomeLayer[zio.Scope](AppLayers.memory ++ defects)
      yield assertTrue(
        unavailable.status == Status.ServiceUnavailable,
        unavailable.error("DATABASE_UNAVAILABLE"),
        unexpected.status == Status.InternalServerError,
        unexpected.error("INTERNAL_ERROR"),
        !unavailable.body.contains(detail),
        !unexpected.body.contains(detail)
      )
    }
  )
