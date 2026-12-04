package tokenscope

import tokenscope.api.ApiRoutes
import tokenscope.application.demo.DemoService
import tokenscope.application.repository.*
import tokenscope.application.service.*
import tokenscope.domain.error.AppError
import tokenscope.infrastructure.config.PostgresConfig
import tokenscope.infrastructure.persistence.memory.*
import tokenscope.infrastructure.persistence.postgres.*
import zio.{ULayer, URLayer, ZLayer}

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

  val postgresRepositories: URLayer[Database, Repositories] =
    PostgresProviderRepository.layer ++ PostgresModelRepository.layer ++
      PostgresProjectRepository.layer ++ PostgresAIRequestRepository.layer

  val postgres: ZLayer[PostgresConfig, AppError, Database & Live] =
    Database.layer >+> (postgresRepositories >+> services)
