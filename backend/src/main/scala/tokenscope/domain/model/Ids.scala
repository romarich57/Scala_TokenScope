package tokenscope.domain.model

import java.util.UUID
import scala.util.Try

// Opaque types: each ID is a UUID at runtime, but the compiler rejects a ProjectId where a ModelId
// is expected, at no cost.
opaque type ProjectId = UUID
object ProjectId:
  def apply(value: UUID): ProjectId = value
  def fromString(raw: String): Option[ProjectId] = parseUuid(raw).map(apply)
  extension (id: ProjectId) def value: UUID = id

opaque type ProviderId = UUID
object ProviderId:
  def apply(value: UUID): ProviderId = value
  def fromString(raw: String): Option[ProviderId] = parseUuid(raw).map(apply)
  extension (id: ProviderId) def value: UUID = id

opaque type ModelId = UUID
object ModelId:
  def apply(value: UUID): ModelId = value
  def fromString(raw: String): Option[ModelId] = parseUuid(raw).map(apply)
  extension (id: ModelId) def value: UUID = id

opaque type RequestId = UUID
object RequestId:
  def apply(value: UUID): RequestId = value
  def fromString(raw: String): Option[RequestId] = parseUuid(raw).map(apply)
  extension (id: RequestId) def value: UUID = id

// UUID.fromString also accepts abbreviated groups; the public contract uses full UUIDs.
private def parseUuid(raw: String): Option[UUID] =
  Try(UUID.fromString(raw)).toOption.filter(_.toString.equalsIgnoreCase(raw))
