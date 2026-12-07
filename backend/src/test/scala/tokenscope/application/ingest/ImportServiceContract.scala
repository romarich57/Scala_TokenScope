package tokenscope.application.ingest

import tokenscope.application.catalog.CatalogSeeder
import tokenscope.application.repository.*
import tokenscope.application.repository.RepositoryFixtures.{
  Repositories,
  ensure,
  ensureUser,
  otherUser,
  userId
}
import tokenscope.application.service.ImportService
import tokenscope.domain.error.AppError
import tokenscope.domain.ingest.ImportTool
import tokenscope.domain.model.*
import tokenscope.infrastructure.ingest.LocalSessionScanner
import zio.{IO, Promise, Scope, ZIO, ZLayer}
import zio.stream.Stream
import zio.test.*

object ImportServiceContract:
  val spec = suite("Local session import contract")(
    test(
      "imports only approved files, keeps metadata and retries changed files without duplicates"
    ) {
      ZIO.scoped {
        for
          home <- SessionFixtures.scoped
          _ <- home.populate
          scanner = new LocalSessionScanner(home.config)
          result <- withImport(scanner) { service =>
            for
              repo <- ZIO.service[AIRequestRepository]
              initial <- service.status(userId)
              first <- service.runOnce(userId)
              rows <- repo.findViews(userId, RequestFilters(), 20)
              repeated <- service.runOnce(userId)
              _ <- home.completeClaudeLine
              third <- service.runOnce(userId)
              after <- service.status(userId)
              projects <- ZIO.serviceWithZIO[ProjectRepository](_.list(userId))
              finalCount <- repo.findViews(userId, RequestFilters(), 20).map(_.size)
            yield
              val claude = rows.map(_.request).find(_.source == RequestSource.ClaudeCode)
              val priced = rows.map(_.request).find(_.costUsd.isDefined)
              val codex = rows.map(_.request).filter(_.source == RequestSource.Codex)
              assertTrue(
                initial.lastReport.isEmpty,
                !initial.running,
                initial.sources.forall(_.available),
                first.sources == List(
                  SourceReport(ImportTool.ClaudeCode, true, 1, 0, 2, 1, 2),
                  SourceReport(ImportTool.Codex, true, 1, 0, 2, 0, 1)
                ),
                first.projectsCreated == 1,
                first.modelsCreated == 2,
                first.startedAt.compareTo(first.finishedAt) <= 0,
                rows.size == 4,
                rows.forall(_.request.latencyMs.isEmpty),
                priced.exists(row =>
                  row.usage.contains(TokenUsage(1000, 500, 10000, 2000)) &&
                    row.costUsd.contains(BigDecimal("0.032000000000"))
                ),
                claude.isDefined,
                rows.exists(row =>
                  row.request.status == RequestStatus.Error && row.request.costUsd.isEmpty
                ),
                codex.exists(_.usage.contains(TokenUsage(60, 10, 40, 0))),
                codex.forall(_.costUsd.isEmpty),
                !rows.toString.contains("SECRET-PROMPT-CONTENT"),
                !first.toString.contains("SECRET-PROMPT-CONTENT"),
                repeated.sources.forall(source =>
                  source.filesSkippedUnchanged == 1 && source.imported == 0
                ),
                third.sources.headOption
                  .contains(SourceReport(ImportTool.ClaudeCode, true, 1, 0, 1, 3, 1)),
                third.sources.lastOption.exists(_.filesSkippedUnchanged == 1),
                third.projectsCreated == 1,
                third.modelsCreated == 0,
                projects.map(_.slug).toSet == Set("shared", "shared-2"),
                finalCount == 5,
                after.lastReport.contains(third),
                !after.running
              )
          }
        yield result
      }
    },
    test("treats missing source roots as unavailable and returns an empty report") {
      ZIO.scoped {
        for
          home <- SessionFixtures.scoped
          result <- withImport(new LocalSessionScanner(home.config)) { service =>
            for
              report <- service.runOnce(userId)
              status <- service.status(userId)
            yield assertTrue(
              report.sources.size == 2,
              report.sources.forall(source =>
                !source.available && source.filesScanned == 0 && source.imported == 0
              ),
              status.sources.forall(!_.available)
            )
          }
        yield result
      }
    },
    test("imports the same files into each user's account, with separate reports") {
      ZIO.scoped {
        for
          home <- SessionFixtures.scoped
          _ <- home.populate
          scanner = new LocalSessionScanner(home.config)
          result <- withImport(scanner) { service =>
            for
              repo <- ZIO.service[AIRequestRepository]
              _ <- ensure(otherUser)
              mine <- service.runOnce(userId)
              theirs <- service.runOnce(otherUser.id)
              myRows <- repo.findViews(userId, RequestFilters(), 20)
              theirRows <- repo.findViews(otherUser.id, RequestFilters(), 20)
              myStatus <- service.status(userId)
              theirStatus <- service.status(otherUser.id)
            yield assertTrue(
              mine.sources.map(_.imported).sum == 4,
              theirs.sources.map(_.imported).sum == 4,
              theirs.sources.forall(_.filesSkippedUnchanged == 0),
              myRows.size == 4 && theirRows.size == 4,
              myRows.map(_.request.id).toSet.intersect(theirRows.map(_.request.id).toSet).isEmpty,
              theirRows.forall(_.request.userId == otherUser.id),
              myStatus.lastReport.contains(mine),
              theirStatus.lastReport.contains(theirs)
            )
          }
        yield result
      }
    },
    test("G: a concurrent import immediately fails, then unchanged files are safely skipped") {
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
          result <- withImport(gated) { service =>
            for
              worker <- service.runOnce(userId).forkScoped
              _ <- entered.await
              busy <- service.status(userId)
              rejected <- service.runOnce(userId).either
              _ <- release.succeed(())
              first <- worker.join
              next <- service.runOnce(userId)
              rows <- ZIO.serviceWithZIO[AIRequestRepository](
                _.findViews(userId, RequestFilters(), 20)
              )
            yield assertTrue(
              busy.running,
              rejected == Left(AppError.ImportAlreadyRunning),
              first.sources.map(_.imported).sum == 4,
              next.sources.forall(_.filesSkippedUnchanged == 1),
              rows.size == 4,
              rows.map(_.request.id).toSet.size == 4
            )
          }
        yield result
      }
    },
    test("an unreadable file does not fail the import and is read again next time") {
      ZIO.scoped {
        for
          home <- SessionFixtures.scoped
          _ <- home.populate
          failed <- zio.Ref.make(false)
          scanner = new LocalSessionScanner(home.config)
          unreliable = new SessionScanner:
            export scanner.{available, scan}
            def lines(file: SessionFile): Stream[AppError, String] =
              if file.path != home.claudeSession then scanner.lines(file)
              else
                zio.stream.ZStream.unwrap(failed.getAndSet(true).map {
                  case false =>
                    zio.stream.ZStream.fail(AppError.StorageUnavailable("test file interruption"))
                  case true => scanner.lines(file)
                })
          result <- withImport(unreliable) { service =>
            for
              first <- service.runOnce(userId)
              status <- service.status(userId)
              retried <- service.runOnce(userId)
            yield assertTrue(
              first.sources.headOption.exists(report =>
                report.filesScanned == 1 && report.imported == 0
              ),
              first.sources.lastOption.exists(_.imported == 2),
              status.lastReport.contains(first),
              !status.running,
              retried.sources.headOption.exists(report =>
                report.filesScanned == 1 && report.filesSkippedUnchanged == 0 &&
                  report.imported == 2
              ),
              retried.sources.lastOption.exists(_.filesSkippedUnchanged == 1)
            )
          }
        yield result
      }
    }
  )

  private def withImport[E, A](
      scanner: SessionScanner
  )(
      check: ImportService => ZIO[Repositories & Scope, E, A]
  ): ZIO[Repositories & Scope, E | AppError, A] =
    (ensureUser *> CatalogSeeder.seed *> ZIO.serviceWithZIO[ImportService](check))
      .provideSomeLayer[Repositories & Scope](ZLayer.succeed(scanner) >>> ImportService.layer)
