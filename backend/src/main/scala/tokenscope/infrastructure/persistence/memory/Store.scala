package tokenscope.infrastructure.persistence.memory

import tokenscope.domain.model.*
import zio.{Ref, ULayer, ZLayer}

/** The whole in-memory database as one immutable value. The four repositories share a single
  * `Ref[Store]`, so a write that touches several maps (a request and the project it references, for
  * instance) is checked and published in one atomic step, like a transaction.
  */
final case class Store(
    users: Map[UserId, User],
    providers: Map[ProviderId, Provider],
    models: Map[ModelId, Model],
    projects: Map[ProjectId, Project],
    requests: Map[RequestId, AIRequest]
):
  private[memory] def view(request: AIRequest): RequestView =
    val project = projects(request.projectId)
    val model = models(request.modelId)
    val provider = providers(model.providerId)
    // The insertions enforce all foreign keys and catalogue entries cannot be removed.
    RequestView(
      request,
      project.name,
      provider.id,
      provider.slug,
      provider.name,
      model.modelIdentifier,
      model.name
    )

object Store:
  /** Created once per application: in memory mode this `Ref` is the only source of truth. */
  val layer: ULayer[Ref[Store]] =
    ZLayer.fromZIO(Ref.make(Store(Map.empty, Map.empty, Map.empty, Map.empty, Map.empty)))
