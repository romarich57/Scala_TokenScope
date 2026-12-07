package tokenscope.api.dto

import zio.schema.{Schema, derived}

final case class TelemetrySettingsBody(enabled: Boolean) derives Schema
final case class TelemetryStatusResponse(enabled: Boolean, lastClaude: Option[String], lastCodex: Option[String], credentialConfigured: Boolean) derives Schema
final case class TelemetrySettingsResponse() derives Schema
final case class OtlpValue(stringValue: Option[String], intValue: Option[String]) derives Schema
final case class OtlpAttribute(key: String, value: OtlpValue) derives Schema
final case class OtlpResource(attributes: List[OtlpAttribute]) derives Schema
final case class OtlpLogRecord(timeUnixNano: Option[String], attributes: List[OtlpAttribute]) derives Schema
final case class OtlpScopeLogs(logRecords: List[OtlpLogRecord]) derives Schema
final case class OtlpResourceLogs(resource: Option[OtlpResource], scopeLogs: List[OtlpScopeLogs]) derives Schema
final case class OtlpLogsBody(resourceLogs: List[OtlpResourceLogs]) derives Schema
final case class OtlpPartialSuccess(rejectedLogRecords: String, errorMessage: String) derives Schema
final case class OtlpLogsResponse(partialSuccess: Option[OtlpPartialSuccess]) derives Schema
