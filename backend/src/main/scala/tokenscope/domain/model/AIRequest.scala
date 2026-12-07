package tokenscope.domain.model

import java.time.Instant

/** One recorded call to a model.
  *
  * Unknown values are `None`, never zero (PRD §4.2): `usage` is unknown when the caller did not
  * report tokens, `pricing` when the model had no prices, and `costUsd` when either is unknown.
  * `pricing` is a copy of the model's prices at recording time, so the cost of past consumptions
  * never changes. `version` starts at 1 and is incremented by the repository on each update
  * (optimistic locking).
  */
final case class AIRequest(
    id: RequestId,
    userId: UserId,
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
