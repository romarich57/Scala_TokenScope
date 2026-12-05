package tokenscope.domain.model

import java.time.Instant

/** Optional filters shared by the history, the statistics and the export. The period is half-open:
  * `from` is included and `to` excluded, so consecutive periods never count a request twice.
  */
final case class RequestFilters(
    projectId: Option[ProjectId] = None,
    providerId: Option[ProviderId] = None,
    modelId: Option[ModelId] = None,
    status: Option[RequestStatus] = None,
    source: Option[RequestSource] = None,
    from: Option[Instant] = None,
    to: Option[Instant] = None
):
  /** The in-memory equivalent of the SQL `WHERE` clause built by the PostgreSQL repository. */
  def matches(view: RequestView): Boolean =
    val request = view.request
    projectId.forall(_ == request.projectId) &&
    providerId.forall(_ == view.providerId) &&
    modelId.forall(_ == request.modelId) &&
    status.forall(_ == request.status) &&
    source.forall(_ == request.source) &&
    from.forall(start => !request.occurredAt.isBefore(start)) &&
    to.forall(request.occurredAt.isBefore)
