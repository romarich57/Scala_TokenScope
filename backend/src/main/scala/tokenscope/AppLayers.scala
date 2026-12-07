package tokenscope

import tokenscope.api.ApiRoutes
import tokenscope.application.demo.DemoService
import tokenscope.application.ingest.SessionScanner
import tokenscope.application.repository.*
import tokenscope.application.service.*
import tokenscope.domain.error.AppError
import tokenscope.infrastructure.config.PostgresConfig
import tokenscope.infrastructure.persistence.memory.*
import tokenscope.infrastructure.persistence.postgres.*
import zio.{ULayer, URLayer, ZLayer}

/** Composition root: the only place that chooses concrete implementations. The services depend on
  * the repository traits, so the memory and PostgreSQL modes share every line of business code.
  */
object AppLayers:
  type Repositories = AuthRepository & ProviderRepository & ModelRepository & ProjectRepository &
    AIRequestRepository & TelemetrySettingsRepository
  type Live = Repositories & ApiRoutes.Services

  // One `Ref[Store]` shared by the store-backed repositories, so a write can check all of them.
  // Telemetry choices are independent of the other data and keep their own `Ref`.
  private val memoryRepositories: ULayer[Repositories] = Store.layer >>> (
    InMemoryAuthRepository.layer ++ InMemoryProviderRepository.layer ++
      InMemoryModelRepository.layer ++ InMemoryProjectRepository.layer ++
      InMemoryAIRequestRepository.layer
  ) ++ MemoryTelemetrySettings.layer

  val services: URLayer[Repositories & SessionScanner, ApiRoutes.Services] =
    (SessionStore.layer >>> AuthService.layer) ++ RequestService.layer ++ StatsService.layer ++
      ProjectService.layer ++ ProviderService.layer ++ ModelService.layer ++ DemoService.layer ++
      ImportService.layer ++ TelemetryService.layer

  val memory: URLayer[SessionScanner, Live] =
    ZLayer.makeSome[SessionScanner, Live](memoryRepositories, services)

  val postgresRepositories: URLayer[Database, Repositories] =
    PostgresAuthRepository.layer ++ PostgresProviderRepository.layer ++
      PostgresModelRepository.layer ++ PostgresProjectRepository.layer ++
      PostgresAIRequestRepository.layer ++ PostgresTelemetrySettings.layer

  val postgres: ZLayer[PostgresConfig & SessionScanner, AppError, Database & Live] =
    ZLayer.makeSome[PostgresConfig & SessionScanner, Database & Live](
      Database.layer,
      postgresRepositories,
      services
    )
