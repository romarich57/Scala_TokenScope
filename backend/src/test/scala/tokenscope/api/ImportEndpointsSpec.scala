package tokenscope.api

import tokenscope.AppLayers
import tokenscope.application.catalog.CatalogSeeder
import tokenscope.application.ingest.{SessionFile, SessionFixtures, SessionScanner, SourceFiles}
import tokenscope.domain.error.AppError
import tokenscope.domain.ingest.ImportTool
import tokenscope.infrastructure.ingest.LocalSessionScanner
import zio.{IO, Promise, Scope, ZIO, ZLayer}
import zio.http.{Method, Status}
import zio.json.ast.Json
import zio.stream.Stream
import zio.test.*
import ApiTestSupport.*

object ImportEndpointsSpec extends ZIOSpecDefault:
  private val path = s"$prefix/imports/local"

  def spec = suite("Local session import HTTP endpoints")(
    test("reports an import, refuses a simultaneous POST and exposes the latest report") {
      ZIO.scoped {
        for
          home <- SessionFixtures.scoped
          _ <- home.populate
          entered <- Promise.make[Nothing, Unit]
          release <- Promise.make[Nothing, Unit]
          scanner = new LocalSessionScanner(home.config)
          gated = new SessionScanner:
            def available(tool: ImportTool): IO[AppError, Boolean] = scanner.available(tool)
            def scan(tool: ImportTool): IO[AppError, SourceFiles] =
              entered.succeed(()) *> release.await *> scanner.scan(tool)
            def lines(file: SessionFile): Stream[AppError, String] = scanner.lines(file)
          result <- (for
            _ <- CatalogSeeder.seed
            before <- call(s"$path/status")
            job <- call(path, Method.POST).forkScoped
            _ <- entered.await
            busy <- call(s"$path/status")
            conflict <- call(path, Method.POST)
            _ <- release.succeed(())
            loaded <- job.join
            state <- call(s"$path/status")
            spec <- call("/openapi.json")
          yield assertTrue(
            before.status == Status.Ok,
            before.json("lastReport").contains(Json.Null),
            busy.json("running").contains(Json.Bool(true)),
            conflict.status == Status.Conflict,
            conflict.error("IMPORT_ALREADY_RUNNING"),
            conflict.text("error", "details", "running").contains("true"),
            loaded.status == Status.Ok,
            loaded.json("projectsCreated").contains(Json.Num(1)),
            loaded.json("sources").exists {
              case Json.Arr(sources) => sources.size == 2; case _ => false
            },
            state.json("running").contains(Json.Bool(false)),
            state.json("lastReport") == loaded.json(),
            !loaded.body.contains("SECRET-PROMPT-CONTENT"),
            !loaded.body.contains("/work/shared"),
            spec.json("paths", path, "post", "responses", "409").isDefined,
            spec.json("paths", s"$path/status", "get").isDefined
          )).provideSomeLayer[Scope](ZLayer.succeed[SessionScanner](gated) >>> AppLayers.memory)
        yield result
      }
    }
  )
