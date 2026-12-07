package tokenscope.infrastructure.persistence.postgres

import java.sql.PreparedStatement
import java.time.Instant
import java.time.temporal.ChronoUnit.MICROS
import tokenscope.domain.model.{RequestFilters, SortField, SortOrder, UserId}

/** SQL fragments for reading consumptions. Filter values are always bound as parameters; only fixed
  * text from this file is concatenated into the query.
  */
private[postgres] object RequestSql:
  val joins: String =
    """ FROM ai_requests r
      |JOIN projects p ON p.id = r.project_id
      |JOIN models m ON m.id = r.model_id
      |JOIN providers v ON v.id = m.provider_id""".stripMargin

  val columns: String =
    """r.*, p.name AS project_name, v.id AS joined_provider_id, v.slug AS provider_slug,
      |v.name AS provider_name, m.model_identifier, m.name AS model_name""".stripMargin

  private type Argument = (PreparedStatement, Int) => Unit

  /** A `WHERE` clause and the binding of its parameters, kept together so their order matches. */
  final class Where private[RequestSql] (parts: List[(String, Argument)]):
    def sql: String = if parts.isEmpty then "" else parts.map(_._1).mkString(" WHERE ", " AND ", "")

    /** Binds the filter values and returns the index of the next free parameter. */
    def bind(statement: PreparedStatement): Int =
      parts.iterator.zipWithIndex.foreach { case ((_, set), index) => set(statement, index + 1) }
      parts.size + 1

  def filters(userId: UserId, filters: RequestFilters): Where =
    val userTerm: (String, Argument) = ("r.user_id = ?", (s, i) => s.setObject(i, userId.value))
    val parts = userTerm :: List(
      term(filters.projectId, "r.project_id = ?")((s, i, v) => s.setObject(i, v.value)),
      term(filters.providerId, "m.provider_id = ?")((s, i, v) => s.setObject(i, v.value)),
      term(filters.modelId, "r.model_id = ?")((s, i, v) => s.setObject(i, v.value)),
      term(filters.status, "r.status = ?")((s, i, v) => s.setString(i, v.wire)),
      term(filters.source, "r.source = ?")((s, i, v) => s.setString(i, v.wire)),
      term(filters.from, "r.occurred_at >= ?")((s, i, v) => Jdbc.instant(s, i, ceilingMicros(v))),
      term(filters.to, "r.occurred_at < ?")((s, i, v) => Jdbc.instant(s, i, ceilingMicros(v)))
    ).flatten
    new Where(parts)

  def orderBy(field: SortField, order: SortOrder): String =
    // SQL syntax comes only from the typed allowlist. Canonical UUIDs break all remaining ties.
    val expression = field match
      case SortField.OccurredAt  => "r.occurred_at"
      case SortField.Cost        => "r.cost_usd"
      case SortField.TotalTokens =>
        "(r.input_tokens + r.output_tokens + r.cache_read_tokens + r.cache_write_tokens)"
      case SortField.Latency => "r.latency_ms"
    val direction = order match
      case SortOrder.Asc  => "ASC"
      case SortOrder.Desc => "DESC"
    s" ORDER BY $expression $direction NULLS LAST, r.id ASC"

  private def term[A](value: Option[A], clause: String)(
      bind: (PreparedStatement, Int, A) => Unit
  ): Option[(String, Argument)] =
    value.map(v => (clause, (s, i) => bind(s, i, v)))

  private def ceilingMicros(value: Instant): Instant =
    // The stored instants are on a microsecond grid. Ceil both bounds to preserve [from, to).
    val truncated = value.truncatedTo(MICROS)
    if value == truncated then truncated else truncated.plus(1, MICROS)
