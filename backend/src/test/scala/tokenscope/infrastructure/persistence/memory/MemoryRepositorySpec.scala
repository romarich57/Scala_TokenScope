package tokenscope.infrastructure.persistence.memory

import tokenscope.application.repository.{
  AIRequestRepositoryContract,
  CatalogRepositoryContract,
  ImportRepositoryContract,
  RepositoryFixtures
}
import tokenscope.application.repository.RepositoryFixtures.Repositories
import zio.{ULayer, ZLayer}
import zio.test.*

object MemoryRepositorySpec extends ZIOSpecDefault:
  val repositories: ULayer[RepositoryFixtures.Repositories] = Store.layer >>> (
    InMemoryAuthRepository.layer ++ InMemoryAIRequestRepository.layer ++
      InMemoryModelRepository.layer ++ InMemoryProjectRepository.layer ++
      InMemoryProviderRepository.layer
  )
  def spec = suite("Memory repositories")(
    AIRequestRepositoryContract.spec(repositories),
    CatalogRepositoryContract.spec(repositories),
    ImportRepositoryContract.spec(repositories)
  )
