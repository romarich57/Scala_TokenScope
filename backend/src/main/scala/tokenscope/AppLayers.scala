package tokenscope

import tokenscope.api.ApiRoutes
import tokenscope.application.demo.DemoService
import tokenscope.application.repository.*
import tokenscope.application.service.*
import tokenscope.infrastructure.persistence.memory.*
import zio.{ULayer, ZLayer}

object AppLayers:
  type Repositories = ProviderRepository & ModelRepository & ProjectRepository & AIRequestRepository
  type Live = Repositories & ApiRoutes.Services

  private val memoryRepositories: ULayer[Repositories] = Store.layer >>> (
    InMemoryProviderRepository.layer ++ InMemoryModelRepository.layer ++
      InMemoryProjectRepository.layer ++ InMemoryAIRequestRepository.layer
  )

  val services: ZLayer[Repositories, Nothing, ApiRoutes.Services] =
    RequestService.layer ++ StatsService.layer ++ ProjectService.layer ++
      ProviderService.layer ++ ModelService.layer ++ DemoService.layer

  val memory: ULayer[Live] = memoryRepositories >+> services
