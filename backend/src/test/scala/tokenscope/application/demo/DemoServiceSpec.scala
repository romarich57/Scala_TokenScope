package tokenscope.application.demo

import java.time.{LocalDate, ZoneOffset}
import tokenscope.application.catalog.CatalogSeeder
import tokenscope.application.repository.AIRequestRepository
import tokenscope.domain.model.{RequestFilters, RequestSource, RequestStatus}
import tokenscope.infrastructure.persistence.memory.MemoryRepositorySpec
import zio.ZIO
import zio.test.*

object DemoServiceSpec extends ZIOSpecDefault:
  private val today = LocalDate.parse("2026-12-04")

  def spec = suite("Demo dataset and loader")(
    test("generates stable IDs and a representative, explicitly labeled 30-day dataset") {
      val first = DemoDataset.generate(today)
      val nextDay = DemoDataset.generate(today.plusDays(1))
      val rows = first.requests
      val dates = rows.map(row => LocalDate.ofInstant(row.occurredAt, ZoneOffset.UTC)).toSet
      val errors = rows.count(_.status == RequestStatus.Error)
      val unknown = rows.count(_.usage.isEmpty)
      assertTrue(
        first == DemoDataset.generate(today),
        first.projects.size == 4,
        first.models.size == 3,
        rows.size == 480,
        rows.forall(_.source == RequestSource.Demo),
        dates == (0 until 30).map(day => today.minusDays(day.toLong)).toSet,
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
        _ <- TestClock.setTime(today.atStartOfDay().toInstant(ZoneOffset.UTC))
        _ <- CatalogSeeder.seed
        requests <- ZIO.service[AIRequestRepository]
        service <- ZIO.service[DemoService]
        before <- requests.findViews(RequestFilters(), 500)
        loaded <- service.load
        repeated <- service.load
        _ <- TestClock.adjust(zio.Duration.fromSeconds(86400))
        next <- service.load
        rows <- requests.findViews(RequestFilters(source = Some(RequestSource.Demo)), 500)
      yield assertTrue(
        before.isEmpty,
        loaded == DemoLoadReport(4, 3, 480, 0),
        repeated == DemoLoadReport(0, 0, 0, 480),
        next == repeated,
        rows.size == 480
      )
    }
  ).provideSomeLayer[TestEnvironment](MemoryRepositorySpec.repositories >+> DemoService.layer)
