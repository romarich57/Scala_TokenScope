package tokenscope.domain.model

import java.time.Instant

final case class RequestFilters(
    projectId: Option[ProjectId] = None,
    providerId: Option[ProviderId] = None,
    modelId: Option[ModelId] = None,
    status: Option[RequestStatus] = None,
    source: Option[RequestSource] = None,
    from: Option[Instant] = None,
    to: Option[Instant] = None
):
  def matches(view: RequestView): Boolean =
    val request = view.request
    projectId.forall(_ == request.projectId) &&
    providerId.forall(_ == view.providerId) &&
    modelId.forall(_ == request.modelId) &&
    status.forall(_ == request.status) &&
    source.forall(_ == request.source) &&
    from.forall(start => !request.occurredAt.isBefore(start)) &&
    to.forall(request.occurredAt.isBefore)
