package tokenscope.domain.ingest

import java.time.Instant
import tokenscope.domain.model.{DeterministicUuid, Model, ModelId, ProviderId}

object ImportedModel:
  def candidate(providerId: ProviderId, identifier: String, now: Instant): Model =
    val label =
      if identifier.codePointCount(0, identifier.length) <= 150 then identifier
      else identifier.substring(0, identifier.offsetByCodePoints(0, 150))
    val id = ModelId(DeterministicUuid.from(s"local-model:${providerId.value}/$identifier"))
    Model(id, providerId, label, identifier, None, now, now)
