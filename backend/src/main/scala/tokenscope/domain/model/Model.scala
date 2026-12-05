package tokenscope.domain.model

import java.time.Instant

final case class Model(
    id: ModelId,
    providerId: ProviderId,
    name: String,
    modelIdentifier: String,
    pricing: Option[ModelPricing],
    createdAt: Instant,
    updatedAt: Instant
)
