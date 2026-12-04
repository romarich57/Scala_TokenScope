package tokenscope.api.csv

import tokenscope.api.dto.WireNumbers
import tokenscope.domain.model.RequestView

/** Renders consumptions as RFC 4180 CSV: CRLF line endings, quoted cells when needed, an empty cell
  * for an unknown value (never 0) and amounts as plain decimals.
  */
object CsvExporter:
  private val header = List(
    "id",
    "occurred_at",
    "project",
    "provider",
    "model",
    "source",
    "input_tokens",
    "output_tokens",
    "cache_read_tokens",
    "cache_write_tokens",
    "total_tokens",
    "input_price_per_million_usd",
    "output_price_per_million_usd",
    "cache_read_price_per_million_usd",
    "cache_write_price_per_million_usd",
    "cost_usd",
    "latency_ms",
    "status"
  )
  // A spreadsheet may run a cell starting with one of these characters as a formula (CSV injection).
  private val formulaPrefixes = Set('=', '+', '-', '@', '\t', '\r')

  def render(rows: List[RequestView]): String =
    (header.mkString(",") :: rows.map(renderRow)).mkString("", "\r\n", "\r\n")

  private def renderRow(view: RequestView): String =
    val request = view.request
    val usage = request.usage
    val pricing = request.pricing
    List(
      request.id.value.toString,
      request.occurredAt.toString,
      text(view.projectName),
      text(view.providerSlug),
      text(view.modelIdentifier),
      request.source.wire,
      value(usage.map(_.inputTokens))(_.toString),
      value(usage.map(_.outputTokens))(_.toString),
      value(usage.map(_.cacheReadTokens))(_.toString),
      value(usage.map(_.cacheWriteTokens))(_.toString),
      value(usage.map(_.total))(_.toString),
      value(pricing.map(_.inputPricePerMillion))(WireNumbers.plain),
      value(pricing.map(_.outputPricePerMillion))(WireNumbers.plain),
      value(pricing.flatMap(_.cacheReadPricePerMillion))(WireNumbers.plain),
      value(pricing.flatMap(_.cacheWritePricePerMillion))(WireNumbers.plain),
      value(request.costUsd)(WireNumbers.cost),
      value(request.latencyMs)(_.toString),
      request.status.wire
    ).map(escape).mkString(",")

  private def value[A](optional: Option[A])(format: A => String): String = optional.fold("")(format)

  private def text(raw: String): String =
    // Prefix before CSV escaping so a spreadsheet treats formula-like cells as literal text.
    if raw.headOption.exists(formulaPrefixes.contains) then "'" + raw else raw

  private def escape(raw: String): String =
    if raw.exists(c => c == ',' || c == '"' || c == '\r' || c == '\n') then
      "\"" + raw.replace("\"", "\"\"") + "\""
    else raw
