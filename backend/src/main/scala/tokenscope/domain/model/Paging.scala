package tokenscope.domain.model

final case class PageRequest(page: Int, limit: Int, sort: SortField, order: SortOrder):
  def offset: Long = (page.toLong - 1) * limit

final case class Page[A](items: List[A], total: Long):
  def totalPages(limit: Int): Long =
    (total / limit) + (if total % limit == 0 then 0 else 1)

object Paging:
  /** Sorts like the SQL `ORDER BY` of the PostgreSQL repository, so both modes return identical
    * pages: unknown values come last in both directions, and equal keys are ordered by ID.
    */
  def sortViews(
      views: List[RequestView],
      sort: SortField,
      order: SortOrder
  ): List[RequestView] =
    sort match
      case SortField.OccurredAt  => sortByKnown(views, order)(v => Some(v.request.occurredAt))
      case SortField.Cost        => sortByKnown(views, order)(_.request.costUsd)
      case SortField.TotalTokens => sortByKnown(views, order)(_.request.usage.map(_.total))
      case SortField.Latency     => sortByKnown(views, order)(_.request.latencyMs)

  private def sortByKnown[A: Ordering](views: List[RequestView], order: SortOrder)(
      key: RequestView => Option[A]
  ): List[RequestView] =
    val knownOrdering = if order == SortOrder.Asc then Ordering[A] else Ordering[A].reverse
    val nullableOrdering: Ordering[Option[A]] = Ordering.fromLessThan {
      case (Some(left), Some(right)) => knownOrdering.lt(left, right)
      case (Some(_), None)           => true
      case _                         => false
    }
    // Canonical UUID text follows PostgreSQL's byte order, unlike Java UUID.compareTo.
    views.sortBy(v => (key(v), v.request.id.value.toString))(using
      Ordering.Tuple2(using nullableOrdering, Ordering.String)
    )
