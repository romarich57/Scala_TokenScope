package tokenscope.domain.analytics

import tokenscope.domain.model.{ProjectId, RequestView}

/** Totals grouped by provider, model or project, from the same list of rows as the summary. */
object Breakdowns:
  def byProvider(views: List[RequestView]): List[Breakdown[ProviderKey]] =
    aggregate(views)(_.providerId, _.value.toString) { view =>
      (ProviderKey(view.providerId, view.providerSlug), view.providerName)
    }

  def byModel(views: List[RequestView]): List[Breakdown[ModelKey]] =
    aggregate(views)(_.request.modelId, _.value.toString) { view =>
      (ModelKey(view.request.modelId, view.modelIdentifier, view.providerSlug), view.modelName)
    }

  def byProject(views: List[RequestView]): List[Breakdown[ProjectId]] =
    aggregate(views)(_.request.projectId, _.value.toString)(v =>
      (v.request.projectId, v.projectName)
    )

  private def aggregate[I, K](views: List[RequestView])(
      identify: RequestView => I,
      stableId: I => String
  )(describe: RequestView => (K, String)): List[Breakdown[K]] =
    val groups = views.groupBy(identify).iterator.flatMap { (id, rows) =>
      rows.headOption.map { row =>
        val (key, name) = describe(row)
        val summary = StatsCalculator.summary(rows)
        val metrics = GroupMetrics(
          summary.requestCount,
          summary.tokens.total,
          summary.knownCostUsd,
          summary.averageLatencyMs
        )
        (stableId(id), Breakdown(key, name, metrics))
      }
    }
    // Most expensive first, then most tokens; name and ID make the order total, so equal groups are
    // always listed in the same order.
    val order = Ordering.Tuple4(using
      Ordering[BigDecimal].reverse,
      Ordering[BigInt].reverse,
      Ordering.String,
      Ordering.String
    )
    groups.toList
      .sortBy { (id, group) =>
        (group.metrics.knownCostUsd, group.metrics.totalTokens, group.name, id)
      }(using order)
      .map(_._2)
