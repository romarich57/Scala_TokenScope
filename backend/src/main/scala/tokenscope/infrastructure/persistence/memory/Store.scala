package tokenscope.infrastructure.persistence.memory

import tokenscope.domain.model.*
import zio.{Ref, ULayer, ZLayer}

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
  val layer: ULayer[Ref[Store]] =
    ZLayer.fromZIO(Ref.make(Store(Map.empty, Map.empty, Map.empty, Map.empty, Map.empty)))