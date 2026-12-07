package tokenscope.application.demo

import java.time.{Duration, Instant}
import tokenscope.application.catalog.CatalogSeeder
import tokenscope.application.repository.{AIRequestRepository, RepositoryFixtures}
import tokenscope.domain.model.{RequestFilters, RequestSource, RequestStatus}
import tokenscope.infrastructure.persistence.memory.MemoryRepositorySpec
import zio.ZIO
import zio.test.*

object DemoServiceSpec extends ZIOSpecDefault:
  private val now = Instant.parse("2026-12-04T15:54:00Z")
  private val userId = RepositoryFixtures.userId

  def spec = suite("Demo dataset and loader")(
    test("generates stable IDs and a representative, explicitly labeled 30-day dataset") {
      val first = DemoDataset.generate(userId, now)
      val nextDay = DemoDataset.generate(userId, now.plus(Duration.ofDays(1)))
      val rows = first.requests
      val oldest = now.minus(Duration.ofDays(30))
      val errors = rows.count(_.status == RequestStatus.Error)
      val unknown = rows.count(_.usage.isEmpty)
      assertTrue(
        first == DemoDataset.generate(userId, now),
        first.projects.size == 4,
        first.models.size == 3,
        rows.size == 480,
        rows.forall(_.source == RequestSource.Demo),
        rows.forall(row => !row.occurredAt.isAfter(now) && row.occurredAt.isAfter(oldest)),
        rows.exists(_.occurredAt.isAfter(now.minus(Duration.ofDays(1)))),
        first.projects.forall(_.createdAt == oldest),
        rows.map(_.id) == nextDay.requests.map(_.id),
        errors > 24,
        errors < 54,
        unknown > 12,
        unknown < 38,
        rows.exists(_.usage.exists(_.cacheReadTokens > 0)),
        rows.exists(_.costUsd.isEmpty),
        rows.exists(_.costUsd.contains(BigDecimal(0L)))
      )
    },
    test("manual load is idempotent on the same UTC date and after midnight") {
      for
        _ <- TestClock.setTime(now)
        _ <- RepositoryFixtures.ensureUser
        _ <- CatalogSeeder.seed
        requests <- ZIO.service[AIRequestRepository]
        service <- ZIO.service[DemoService]
        before <- requests.findViews(userId, RequestFilters(), 500)
        loaded <- service.load(userId)
        repeated <- service.load(userId)
        _ <- TestClock.adjust(zio.Duration.fromSeconds(86400))
        next <- service.load(userId)
        rows <- requests.findViews(userId, RequestFilters(source = Some(RequestSource.Demo)), 500)
      yield assertTrue(
        before.isEmpty,
        loaded == DemoLoadReport(4, 3, 480, 0),
        repeated == DemoLoadReport(0, 0, 0, 480),
        next == repeated,
        rows.size == 480
      )
    }
  ).provideSomeLayer[TestEnvironment](MemoryRepositorySpec.repositories >+> DemoService.layer)
