package tokenscope.application.service

import java.time.LocalDate
import java.time.ZoneOffset.UTC
import tokenscope.application.repository.{AIRequestRepository, ProjectRepository}
import tokenscope.domain.analytics.*
import tokenscope.domain.error.AppError
import tokenscope.domain.model.*
import zio.{Clock, IO, UIO, URLayer, ZIO, ZLayer}

/** Everything `GET /api/v1/stats` returns, computed from one snapshot of the matching rows. */
final case class StatsReport(
    summary: Summary,
    daily: List[DailyPoint],
    byProvider: List[Breakdown[ProviderKey]],
    byModel: List[Breakdown[ModelKey]],
    byProject: List[Breakdown[ProjectId]]
)

/** Statistics, rankings and CSV export. Each call reads the matching consumptions once, then runs
  * pure domain functions on that list. All results therefore describe the same set of rows, even
  * while other clients insert data (PRD test E).
  */
final class StatsService(
    requests: AIRequestRepository,
    projectsRepository: ProjectRepository,
    limit: Int
):
  def report(userId: UserId, filters: RequestFilters): IO[AppError, StatsReport] =
    val dayRange = for
      from <- filters.from
      to <- filters.to
      // An exclusive midnight belongs to the previous day, not the next bucket.
      if from.isBefore(to)
    yield LocalDate.ofInstant(from, UTC) -> LocalDate.ofInstant(to.minusNanos(1), UTC)
    snapshot(userId, filters).map(views =>
      StatsReport(
        StatsCalculator.summary(views),
        DailySeries.compute(views, dayRange),
        Breakdowns.byProvider(views),
        Breakdowns.byModel(views),
        Breakdowns.byProject(views)
      )
    )

  def top(
      userId: UserId,
      filters: RequestFilters,
      metric: RankingMetric,
      n: Int
  ): IO[AppError, List[RankingEntry]] =
    snapshot(userId, filters).map(TopN.rank(_, metric, n))

  def projects(userId: UserId, filters: RequestFilters): IO[AppError, List[ProjectStatsRow]] =
    for
      views <- snapshot(userId, filters)
      // Reading projects second keeps every project represented in the snapshot; projects cannot be deleted.
      projects <- projectsRepository.list(userId)
    yield ProjectStats.compute(projects, views)

  def exportRows(userId: UserId, filters: RequestFilters): IO[AppError, List[RequestView]] =
    snapshot(userId, filters).map(Paging.sortViews(_, SortField.OccurredAt, SortOrder.Desc))

  def exportDate: UIO[LocalDate] = Clock.instant.map(LocalDate.ofInstant(_, UTC))

  // Reads at most `limit + 1` rows: one extra row proves the limit is exceeded without counting the
  // table, and memory use stays bounded (PRD §13.6). A separate count could race with inserts.
  private def snapshot(userId: UserId, filters: RequestFilters): IO[AppError, List[RequestView]] =
    requests
      .findViews(userId, filters, limit + 1)
      .flatMap(rows =>
        ZIO.fail(AppError.AnalyticsLimitExceeded(limit)).when(rows.size > limit).as(rows)
      )

object StatsService:
  val layer: URLayer[AIRequestRepository & ProjectRepository, StatsService] = withLimit(100000)

  def withLimit(limit: Int): URLayer[AIRequestRepository & ProjectRepository, StatsService] =
    ZLayer.fromFunction((requests: AIRequestRepository, projects: ProjectRepository) =>
      new StatsService(requests, projects, limit)
    )
