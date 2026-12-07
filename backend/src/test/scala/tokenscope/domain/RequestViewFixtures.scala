package tokenscope.domain

import java.time.Instant
import tokenscope.domain.model.*

private[domain] object RequestViewFixtures:
  val date: Instant = Instant.parse("2026-12-04T10:30:00Z")
  val userId: UserId = UserId.system
  val projectId: ProjectId = ProjectId(DeterministicUuid.from("project:first"))
  val providerId: ProviderId = ProviderId(DeterministicUuid.from("provider:anthropic"))
  val modelId: ModelId = ModelId(DeterministicUuid.from("model:anthropic/test-model"))
  val pricing: ModelPricing = ModelPricing(BigDecimal("2"), BigDecimal("8"), None, None)

  def view(
      key: String,
      usage: Option[TokenUsage] = None,
      cost: Option[BigDecimal] = None,
      latency: Option[Long] = None,
      status: RequestStatus = RequestStatus.Success,
      at: Instant = date
  ): RequestView =
    RequestView(
      AIRequest(
        RequestId(DeterministicUuid.from(key)),
        userId,
        projectId,
        modelId,
        usage,
        Some(pricing),
        cost,
        latency,
        status,
        RequestSource.External,
        at,
        date,
        date,
        1L
      ),
      "Project",
      providerId,
      "anthropic",
      "Anthropic",
      "test-model",
      "Test model"
    )
