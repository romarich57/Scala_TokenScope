package tokenscope.application.ingest

import tokenscope.application.repository.RepositoryFixtures
import tokenscope.application.service.ImportService
import tokenscope.domain.error.AppError
import tokenscope.domain.ingest.ImportTool
import tokenscope.infrastructure.persistence.memory.MemoryRepositorySpec
import zio.{Cause, IO, LogLevel, Queue, ZIO, ZLayer, durationInt}
import zio.stream.{Stream, ZStream}
import zio.test.*

object MemoryImportSpec extends ZIOSpecDefault:
  def spec = suite("Memory import")(
    ImportServiceContract.spec.provideLayer(MemoryRepositorySpec.repositories),
    test("a periodic run skipped by a running import is logged as information, not as a failure") {
      for
        _ <- ImportService.logPeriodicFailure(Cause.fail(AppError.ImportAlreadyRunning))
        _ <- ImportService.logPeriodicFailure(Cause.fail(AppError.StorageUnavailable("test")))
        logs <- ZTestLogger.logOutput
        levels = (text: String) => logs.filter(_.message().contains(text)).map(_.logLevel).toSet
      yield assertTrue(
        levels("import skipped") == Set(LogLevel.Info),
        levels("import failed") == Set(LogLevel.Warning)
      )
    },
    test("periodic import retries an error and stops when the owning scope closes") {
      for
        attempts <- Queue.unbounded[Unit]
        failFirst <- zio.Ref.make(true)
        scanner = new SessionScanner:
          def available(tool: ImportTool): IO[AppError, Boolean] = ZIO.succeed(false)
          def scan(tool: ImportTool): IO[AppError, SourceFiles] =
            if tool != ImportTool.ClaudeCode then ZIO.succeed(SourceFiles(false, Nil))
            else
              attempts.offer(()) *> failFirst.getAndSet(false).flatMap {
                case true  => ZIO.fail(AppError.StorageUnavailable("test import failure"))
                case false => ZIO.succeed(SourceFiles(false, Nil))
              }
          def lines(file: SessionFile): Stream[AppError, String] = ZStream.empty
        _ <- ZIO
          .scoped {
            for
              service <- ZIO.service[ImportService]
              _ <- service.runPeriodically(RepositoryFixtures.userId, 30.seconds)
              _ <- attempts.take
              _ <- TestClock.adjust(30.seconds)
              _ <- attempts.take
            yield ()
          }
          .provideSomeLayer[TestEnvironment](
            (MemoryRepositorySpec.repositories ++ ZLayer
              .succeed[SessionScanner](scanner)) >>> ImportService.layer
          )
        _ <- TestClock.adjust(30.seconds)
        extra <- attempts.poll
      yield assertTrue(extra.isEmpty)
    }
  )
