package tokenscope.application.service

import java.time.Instant
import tokenscope.application.repository.{AuthRepository, RepositoryFixtures}
import tokenscope.domain.error.AppError
import tokenscope.domain.model.{User, UserId}
import tokenscope.infrastructure.persistence.memory.{InMemoryAuthRepository, Store}
import zio.ZIO
import zio.test.*

object AuthServiceSpec extends ZIOSpecDefault:
  private val layer =
    Store.layer >>> InMemoryAuthRepository.layer >+> (SessionStore.layer >>> AuthService.layer)

  private def service = ZIO.service[AuthService]

  def spec = suite("AuthService")(
    test("logs in, authenticates the session and forgets it after logout") {
      for
        auth <- service
        created <- auth.register("  carol  ", "pw")
        (sessionId, profile) <- auth.login("carol", "pw")
        before <- auth.authenticate(sessionId)
        _ <- auth.logout(sessionId)
        after <- auth.authenticate(sessionId).either
      yield assertTrue(
        created.username == "carol",
        profile == created,
        before == created,
        after == Left(AppError.Unauthorized("Invalid session"))
      )
    },
    test("rejects blank and oversized usernames and passwords") {
      for
        auth <- service
        blank <- auth.register(" ", "pw").either
        noPassword <- auth.register("dave", "").either
        longName <- auth.register("a" * 101, "pw").either
        longPassword <- auth.register("dave", "p" * 256).either
        limits <- auth.register("b" * 100, "p" * 255).either
      yield assertTrue(
        blank.left.exists(_.isInstanceOf[AppError.Validation]),
        noPassword.left.exists(_.isInstanceOf[AppError.Validation]),
        longName.left.exists(_.isInstanceOf[AppError.Validation]),
        longPassword.left.exists(_.isInstanceOf[AppError.Validation]),
        limits.isRight
      )
    },
    test("never opens a session or a telemetry identity for the internal system account") {
      val system = User(UserId.system, "system", "system", "tok_system_default", Instant.EPOCH)
      for
        _ <- ZIO.serviceWithZIO[AuthRepository](_.create(system))
        auth <- service
        login <- auth.login("system", "system").either
        telemetry <- auth.findUserByTelemetryToken("tok_system_default")
      yield assertTrue(
        login == Left(AppError.Unauthorized("Invalid username or password")),
        telemetry.isEmpty
      )
    },
    test("issues distinct session IDs and telemetry tokens and resolves a token to its owner") {
      for
        auth <- service
        erin <- auth.register("erin", "pw")
        frank <- auth.register("frank", "pw")
        sessions <- ZIO.foreach(1 to 20)(_ => auth.login("erin", "pw").map(_._1))
        owner <- auth.findUserByTelemetryToken(s" ${erin.telemetryToken} ")
      yield assertTrue(
        erin.telemetryToken != frank.telemetryToken,
        sessions.distinct.size == 20,
        owner.contains(erin)
      )
    },
    test("of concurrent registrations with one username, exactly one succeeds") {
      for
        auth <- service
        results <- RepositoryFixtures.simultaneous(List.fill(20)("grace"))(
          auth.register(_, "pw").either
        )
      yield assertTrue(
        results.count(_.isRight) == 1,
        results.count(_ == Left(AppError.DuplicateUsername("grace"))) == 19
      )
    }
  ).provideLayer(layer)
