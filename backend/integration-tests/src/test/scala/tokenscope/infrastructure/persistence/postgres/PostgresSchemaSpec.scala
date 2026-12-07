package tokenscope.infrastructure.persistence.postgres

import java.sql.SQLException
import tokenscope.application.ingest.ImportServiceContract
import tokenscope.application.repository.{
  AIRequestRepositoryContract,
  CatalogRepositoryContract,
  ImportRepositoryContract
}
import tokenscope.application.repository.RepositoryFixtures.*
import tokenscope.domain.model.*
import tokenscope.domain.pricing.CostCalculator
import zio.ZIO
import zio.test.*

object PostgresSchemaSpec extends ZIOSpecDefault:
  def spec = Spec.scoped[TestEnvironment] {
    for
      environment <- PostgresFixture.layer.build.mapError(TestFailure.fail)
      migrated <- Migrations.migrate.provideEnvironment(environment).mapError(TestFailure.fail)
      fresh = PostgresFixture.fresh(environment)
    yield suite("PostgreSQL 18")(
      AIRequestRepositoryContract.spec(fresh),
      CatalogRepositoryContract.spec(fresh),
      ImportRepositoryContract.spec(fresh),
      ImportServiceContract.spec.provideLayer(fresh),
      PostgresConcurrency.spec.provideLayer(fresh),
      schema(migrated).provideLayer(fresh)
    ) @@ TestAspect.sequential
  }

  private def schema(firstMigration: Int) = suite("Schema and precision")(
    test("applies every migration once and reports no work on repeat") {
      for
        repeated <- Migrations.migrate
        database <- ZIO.service[Database]
        ready <- database.ready
      yield assertTrue(firstMigration == 6, repeated == 0, ready)
    },
    test("keeps each user's telemetry choice durably and upserts concurrent changes") {
      for
        _ <- ensureUser
        _ <- ensure(otherUser)
        database <- ZIO.service[Database]
        settings = new PostgresTelemetrySettings(database)
        initial <- settings.enabled(userId)
        _ <- simultaneous(List.fill(20)(true))(settings.setEnabled(userId, _))
        restored <- new PostgresTelemetrySettings(database).enabled(userId)
        other <- settings.enabled(otherUser.id)
        rows <- database.transaction(connection =>
          Jdbc.query(connection, "SELECT count(*) FROM telemetry_settings WHERE user_id = ?")(
            _.setObject(1, userId.value)
          )(Jdbc.first(_)(_.getLong(1)))
        )
        _ <- settings.setEnabled(userId, false)
      yield assertTrue(!initial, restored, !other, rows.contains(1L))
    },
    test("stores the import and telemetry sources of every tool side by side") {
      val sources = List(
        RequestSource.ClaudeCode,
        RequestSource.Codex,
        RequestSource.ClaudeTelemetry,
        RequestSource.CodexTelemetry
      )
      val rows = sources.map(source => request(source.wire).copy(source = source))
      for
        repo <- seed
        _ <- ZIO.foreachDiscard(rows)(repo.create)
        saved <- ZIO.foreach(rows)(row => repo.findById(userId, row.id))
      yield assertTrue(saved.flatten.map(_.source) == sources)
    },
    test("rejects partial token fields and out-of-range totals in direct SQL") {
      val row = request("check")
      val unknown = request("check-unknown").copy(usage = None)
      for
        repo <- seed
        database <- ZIO.service[Database]
        _ <- repo.create(row)
        _ <- repo.create(unknown)
        partial <- database
          .transaction(connection =>
            Jdbc.execute(connection, "UPDATE ai_requests SET input_tokens = ? WHERE id = ?") {
              statement =>
                statement.setLong(1, 1L)
                statement.setObject(2, unknown.id.value)
            }
          )
          .exit
        overflow <- database
          .transaction(connection =>
            Jdbc.execute(connection, "UPDATE ai_requests SET input_tokens = ? WHERE id = ?") {
              statement =>
                statement.setLong(1, Long.MaxValue)
                statement.setObject(2, row.id.value)
            }
          )
          .exit
        stored <- repo.findById(userId, row.id)
        storedUnknown <- repo.findById(userId, unknown.id)
        states = List(partial, overflow).flatMap(_.causeOption.toList.flatMap(_.defects.collect {
          case error: SQLException => error.getSQLState
        }))
      yield assertTrue(
        states == List("23514", "23514"),
        stored.contains(row),
        storedUnknown.contains(unknown)
      )
    },
    test("round-trips an exact 35-digit cost, exceeding the original 30-digit precision") {
      val usage = Some(TokenUsage(Long.MaxValue, 0, 0, 0))
      val prices = Some(ModelPricing(BigDecimal("9999999999.12345678"), BigDecimal(0L), None, None))
      val cost = CostCalculator.computeCost(usage, prices)
      val row = request("large-cost").copy(usage = usage, pricing = prices, costUsd = cost)
      for
        repo <- seed
        _ <- repo.create(row)
        saved <- repo.findById(userId, row.id)
        ordered <- repo
          .list(userId, RequestFilters(), PageRequest(1, 20, SortField.TotalTokens, SortOrder.Desc))
      yield assertTrue(
        saved.contains(row),
        saved
          .flatMap(_.costUsd)
          .map(_.bigDecimal.toPlainString)
          .contains("92233720360463073845557.356141754121"),
        ordered.items.headOption.map(_.request.id).contains(row.id)
      )
    },
    test("preserves inclusive/exclusive comparisons around the stored microsecond") {
      val row = request("micros").copy(occurredAt = now.plusNanos(1501))
      val storedInstant = now.plusNanos(1000)
      for
        repo <- seed
        saved <- repo.create(row)
        included <- repo.findViews(
          userId,
          RequestFilters(from = Some(storedInstant), to = Some(storedInstant.plusNanos(1))),
          5
        )
        after <- repo.findViews(userId, RequestFilters(from = Some(storedInstant.plusNanos(1))), 5)
        before <- repo.findViews(userId, RequestFilters(to = Some(storedInstant)), 5)
      yield assertTrue(
        saved.occurredAt == storedInstant,
        included.map(_.request.id) == List(row.id),
        after.isEmpty,
        before.isEmpty
      )
    }
  )
