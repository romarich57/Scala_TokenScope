package tokenscope.infrastructure.persistence.postgres

import java.sql.PreparedStatement
import tokenscope.domain.model.{AIRequest, UserId}

/** Statements that write a consumption. Insert and update share the first 15 parameters. */
private[postgres] object RequestWrites:
  val insertSql: String =
    """INSERT INTO ai_requests (project_id, model_id, input_tokens, output_tokens, cache_read_tokens,
      |  cache_write_tokens, input_price_snapshot, output_price_snapshot, cache_read_price_snapshot,
      |  cache_write_price_snapshot, cost_usd, latency_ms, status, occurred_at, updated_at,
      |  id, user_id, source, created_at, version)
      |VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""".stripMargin

  // Optimistic locking in one statement: the row changes only if its version is still the expected
  // one, and `version + 1` is computed by PostgreSQL. `source`, `created_at` and `id` never change.
  val updateSql: String =
    """UPDATE ai_requests SET project_id = ?, model_id = ?, input_tokens = ?, output_tokens = ?,
      |  cache_read_tokens = ?, cache_write_tokens = ?, input_price_snapshot = ?, output_price_snapshot = ?,
      |  cache_read_price_snapshot = ?, cache_write_price_snapshot = ?, cost_usd = ?, latency_ms = ?,
      |  status = ?, occurred_at = ?, updated_at = ?, version = version + 1
      |WHERE id = ? AND user_id = ? AND version = ? RETURNING *""".stripMargin

  def insert(statement: PreparedStatement, request: AIRequest): Unit =
    bindFields(statement, request)
    statement.setObject(16, request.id.value)
    statement.setObject(17, request.userId.value)
    statement.setString(18, request.source.wire)
    Jdbc.writeInstant(statement, 19, request.createdAt)
    statement.setLong(20, request.version)

  def update(
      statement: PreparedStatement,
      userId: UserId,
      request: AIRequest,
      expectedVersion: Long
  ): Unit =
    bindFields(statement, request)
    statement.setObject(16, request.id.value)
    statement.setObject(17, userId.value)
    statement.setLong(18, expectedVersion)

  private def bindFields(statement: PreparedStatement, request: AIRequest): Unit =
    statement.setObject(1, request.projectId.value)
    statement.setObject(2, request.modelId.value)
    val usage = request.usage
    Jdbc.optionalLong(statement, 3, usage.map(_.inputTokens))
    Jdbc.optionalLong(statement, 4, usage.map(_.outputTokens))
    Jdbc.optionalLong(statement, 5, usage.map(_.cacheReadTokens))
    Jdbc.optionalLong(statement, 6, usage.map(_.cacheWriteTokens))
    Jdbc.prices(statement, 7, request.pricing)
    Jdbc.decimal(statement, 11, request.costUsd)
    Jdbc.optionalLong(statement, 12, request.latencyMs)
    statement.setString(13, request.status.wire)
    Jdbc.writeInstant(statement, 14, request.occurredAt)
    Jdbc.writeInstant(statement, 15, request.updatedAt)
