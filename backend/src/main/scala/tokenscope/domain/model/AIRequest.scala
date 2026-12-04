package tokenscope.domain.model

import java.time.Instant

final case class AIRequest(
    id: RequestId,
    projectId: ProjectId,
    modelId: ModelId,
    usage: Option[TokenUsage],
    pricing: Option[ModelPricing],
    costUsd: Option[BigDecimal],
    latencyMs: Option[Long],
    status: RequestStatus,
    source: RequestSource,
    occurredAt: Instant,
    createdAt: Instant,
    updatedAt: Instant,
    version: Long
)
