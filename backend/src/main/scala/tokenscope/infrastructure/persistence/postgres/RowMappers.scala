package tokenscope.infrastructure.persistence.postgres

import java.sql.ResultSet
import tokenscope.domain.model.*
import Jdbc.{decimal, instant, optionalLong, uuid}

/** Rebuild domain values from rows. The database constraints already guarantee the invariants
  * (counters all present or all absent, base prices together), so an impossible value is a defect.
  */
private[postgres] object RowMappers:
  def user(row: ResultSet): User =
    User(
      UserId(uuid(row, "id")),
      row.getString("username"),
      row.getString("password"),
      row.getString("telemetry_token"),
      instant(row, "created_at")
    )

  def project(row: ResultSet): Project =
    Project(
      ProjectId(uuid(row, "id")),
      UserId(uuid(row, "user_id")),
      row.getString("name"),
      row.getString("slug"),
      Option(row.getString("description")),
      Option(row.getString("local_path")),
      instant(row, "created_at")
    )

  def provider(row: ResultSet): Provider =
    Provider(
      ProviderId(uuid(row, "id")),
      row.getString("name"),
      row.getString("slug"),
      instant(row, "created_at")
    )

  def model(row: ResultSet): Model =
    Model(
      ModelId(uuid(row, "id")),
      ProviderId(uuid(row, "provider_id")),
      row.getString("name"),
      row.getString("model_identifier"),
      prices(row, "price_per_million"),
      instant(row, "created_at"),
      instant(row, "updated_at")
    )

  def request(row: ResultSet): AIRequest =
    val usage = for
      input <- optionalLong(row, "input_tokens")
      output <- optionalLong(row, "output_tokens")
      read <- optionalLong(row, "cache_read_tokens")
      write <- optionalLong(row, "cache_write_tokens")
    yield TokenUsage(input, output, read, write)
    val status = RequestStatus
      .fromWire(row.getString("status"))
      .getOrElse(throw IllegalStateException("Invalid stored request status"))
    val source = RequestSource
      .fromWire(row.getString("source"))
      .getOrElse(throw IllegalStateException("Invalid stored request source"))
    AIRequest(
      RequestId(uuid(row, "id")),
      UserId(uuid(row, "user_id")),
      ProjectId(uuid(row, "project_id")),
      ModelId(uuid(row, "model_id")),
      usage,
      prices(row, "price_snapshot"),
      decimal(row, "cost_usd"),
      optionalLong(row, "latency_ms"),
      status,
      source,
      instant(row, "occurred_at"),
      instant(row, "created_at"),
      instant(row, "updated_at"),
      row.getLong("version")
    )

  def requestView(row: ResultSet): RequestView =
    RequestView(
      request(row),
      row.getString("project_name"),
      ProviderId(uuid(row, "joined_provider_id")),
      row.getString("provider_slug"),
      row.getString("provider_name"),
      row.getString("model_identifier"),
      row.getString("model_name")
    )

  private def prices(row: ResultSet, suffix: String): Option[ModelPricing] =
    for
      in <- decimal(row, s"input_$suffix")
      out <- decimal(row, s"output_$suffix")
    yield ModelPricing(
      in,
      out,
      decimal(row, s"cache_read_$suffix"),
      decimal(row, s"cache_write_$suffix")
    )
