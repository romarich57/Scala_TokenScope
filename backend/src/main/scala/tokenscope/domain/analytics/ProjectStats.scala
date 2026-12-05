package tokenscope.domain.analytics

import java.time.Instant
import tokenscope.domain.model.{Project, RequestView}

/** One row per project, including projects without any consumption in the period. */
object ProjectStats:
  def compute(projects: List[Project], views: List[RequestView]): List[ProjectStatsRow] =
    val byProject = views.groupBy(_.request.projectId)
    projects
      .map { project =>
        val rows = byProject.getOrElse(project.id, Nil)
        val (metrics, last) = rows.foldLeft((UsageTotals.empty, Option.empty[Instant])) {
          case ((totals, lastAt), view) =>
            val request = view.request
            val latest =
              lastAt.filter(_.isAfter(request.occurredAt)).orElse(Some(request.occurredAt))
            (totals.add(request), latest)
        }
        ProjectStatsRow(
          project,
          metrics.requestCount,
          metrics.tokens.total,
          metrics.knownCostUsd,
          last
        )
      }
      .sortBy(row => (-row.requestCount, row.project.name, row.project.id.value.toString))
