package tokenscope.domain.model

enum RequestStatus(val wire: String):
  case Success extends RequestStatus("SUCCESS")
  case Error extends RequestStatus("ERROR")

object RequestStatus:
  def fromWire(raw: String): Option[RequestStatus] = values.find(_.wire == raw)

/** Origin of a consumption. `CLAUDE_CODE` and `CODEX` are reserved for the local import,
  * `CLAUDE_TELEMETRY` and `CODEX_TELEMETRY` for the OTLP telemetry, and `DEMO` for the
  * demonstration data, so these rows always stay identifiable. The two channels report the same
  * calls but have distinct sources: a call received through both is visibly counted twice, and each
  * channel can be filtered or removed on its own.
  */
enum RequestSource(val wire: String):
  case Manual extends RequestSource("MANUAL")
  case External extends RequestSource("EXTERNAL")
  case Demo extends RequestSource("DEMO")
  case Playground extends RequestSource("PLAYGROUND")
  case ClaudeCode extends RequestSource("CLAUDE_CODE")
  case Codex extends RequestSource("CODEX")
  case ClaudeTelemetry extends RequestSource("CLAUDE_TELEMETRY")
  case CodexTelemetry extends RequestSource("CODEX_TELEMETRY")

object RequestSource:
  def fromWire(raw: String): Option[RequestSource] = values.find(_.wire == raw)

enum SortField(val wire: String):
  case OccurredAt extends SortField("occurredAt")
  case Cost extends SortField("cost")
  case TotalTokens extends SortField("totalTokens")
  case Latency extends SortField("latency")

object SortField:
  def fromWire(raw: String): Option[SortField] = values.find(_.wire == raw)

enum SortOrder(val wire: String):
  case Asc extends SortOrder("asc")
  case Desc extends SortOrder("desc")

object SortOrder:
  def fromWire(raw: String): Option[SortOrder] = values.find(_.wire == raw)

enum RankingMetric(val wire: String):
  case TotalTokens extends RankingMetric("totalTokens")
  case TotalCost extends RankingMetric("totalCost")
  case RequestCount extends RankingMetric("requestCount")
  case AverageLatency extends RankingMetric("averageLatency")

object RankingMetric:
  def fromWire(raw: String): Option[RankingMetric] = values.find(_.wire == raw)
