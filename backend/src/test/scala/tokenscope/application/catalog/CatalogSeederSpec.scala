package tokenscope.application.catalog

import tokenscope.application.repository.{ModelRepository, ProviderRepository}
import tokenscope.application.repository.RepositoryFixtures.now
import tokenscope.domain.model.ModelPricing
import tokenscope.infrastructure.persistence.memory.MemoryRepositorySpec
import zio.ZIO
import zio.test.*

object CatalogSeederSpec extends ZIOSpecDefault:
  def spec = suite("CatalogSeeder")(
    test("amends neither timestamps nor user prices when seeded again") {
      val id = DefaultCatalog.modelId("anthropic", "claude-opus-5-5")
      val custom = Some(ModelPricing(BigDecimal("10"), BigDecimal("30"), None, None))
      for
        _ <- TestClock.setTime(now)
        _ <- CatalogSeeder.seed
        models <- ZIO.service[ModelRepository]
        providers <- ZIO.service[ProviderRepository]
        first <- models.findById(id)
        initialProviders <- providers.list
        _ <- models.updatePricing(id, custom, now.plusSeconds(60))
        _ <- TestClock.adjust(zio.Duration.fromSeconds(120))
        _ <- CatalogSeeder.seed
        after <- models.list(None)
        newProviders <- providers.list
      yield assertTrue(
        initialProviders.map(_.slug).toSet == Set(
          "anthropic",
          "openai",
          "google",
          "mistral",
          "deepseek",
          "local"
        ),
        first.flatMap(_.pricing).flatMap(_.cacheWritePricePerMillion).contains(BigDecimal("8")),
        after.size == 7,
        after.find(_.id == id).flatMap(_.pricing) == custom,
        after.find(_.id == id).exists(_.updatedAt == now.plusSeconds(60)),
        initialProviders == newProviders
      )
    }
  ).provideSomeLayer[TestEnvironment](MemoryRepositorySpec.repositories)
