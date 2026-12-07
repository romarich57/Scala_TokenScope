package tokenscope.application.repository

import tokenscope.domain.error.AppError
import tokenscope.domain.model.*
import zio.{ZIO, ZLayer}
import zio.test.*
import RepositoryFixtures.*

object CatalogRepositoryContract:
  private def projectId(key: String): ProjectId = ProjectId(DeterministicUuid.from(key))
  private def modelId(key: String): ModelId = ModelId(DeterministicUuid.from(key))

  def spec[E >: AppError](repositories: ZLayer[Any, E, Repositories]): Spec[TestEnvironment, E] =
    suite("Catalogue repository contract")(
      test("projects reject a duplicate ID, slug or local path and are listed by slug") {
        val first = project.copy(
          id = projectId("contract:project-b"),
          slug = "zz-b",
          localPath = Some("/contract/b")
        )
        val sameSlug = first.copy(id = projectId("contract:same-slug"), localPath = None)
        val samePath = first.copy(id = projectId("contract:same-path"), slug = "zz-c")
        val sameId = first.copy(slug = "zz-d", localPath = None)
        val dashed = project.copy(id = projectId("contract:project-a"), slug = "zz-a")
        val joined = project.copy(id = projectId("contract:project-joined"), slug = "zza")
        for
          _ <- ensureUser
          projects <- ZIO.service[ProjectRepository]
          created <- projects.create(first)
          slugTaken <- projects.create(sameSlug).either
          pathTaken <- projects.create(samePath).either
          idTaken <- projects.create(sameId).either
          inserted <- projects.insertIfAbsent(joined)
          insertedAgain <- projects.insertIfAbsent(joined)
          conflictingInsert <- projects.insertIfAbsent(samePath)
          _ <- projects.insertIfAbsent(dashed)
          found <- projects.findById(userId, first.id)
          missing <- projects.findById(userId, projectId("contract:absent-project"))
          slugs <- projects.list(userId).map(_.map(_.slug))
        yield assertTrue(
          created == first,
          slugTaken == Left(AppError.DuplicateProject("zz-b")),
          pathTaken == Left(AppError.DuplicateProject("zz-c")),
          idTaken == Left(AppError.DuplicateProject("zz-d")),
          inserted,
          !insertedAgain,
          !conflictingInsert,
          found.contains(first),
          missing.isEmpty,
          slugs == slugs.sorted,
          slugs.filter(_.startsWith("zz")) == List("zz-a", "zz-b", "zza")
        )
      },
      test("models are unique per provider, need a known provider and keep their price updates") {
        val first = model.copy(id = modelId("contract:model-a"), modelIdentifier = "contract-a")
        val duplicate = first.copy(id = modelId("contract:model-copy"))
        val upper = model.copy(id = modelId("contract:model-upper"), modelIdentifier = "Contract-Z")
        val orphan = model.copy(
          id = modelId("contract:model-orphan"),
          providerId = ProviderId(DeterministicUuid.from("contract:absent-provider")),
          modelIdentifier = "orphan"
        )
        val unknown = modelId("contract:absent-model")
        val prices =
          Some(ModelPricing(BigDecimal("1.5"), BigDecimal("6"), Some(BigDecimal("0.15")), None))
        for
          _ <- seed
          models <- ZIO.service[ModelRepository]
          created <- models.create(first)
          duplicateCreate <- models.create(duplicate).either
          orphanCreate <- models.create(orphan).either
          inserted <- models.insertIfAbsent(upper)
          insertedAgain <- models.insertIfAbsent(upper)
          duplicateInsert <- models.insertIfAbsent(duplicate)
          priced <- models.updatePricing(first.id, prices, now.plusSeconds(60))
          cleared <- models.updatePricing(first.id, None, now.plusSeconds(120))
          missing <- models.updatePricing(unknown, prices, now).either
          byIdentifier <- models.findByIdentifier(provider.id, "contract-a")
          own <- models.list(Some(provider.id))
          all <- models.list(None)
          keys = all.map(entry => (entry.modelIdentifier, entry.id.value.toString))
        yield assertTrue(
          created == first,
          duplicateCreate == Left(AppError.DuplicateModel(provider.id, "contract-a")),
          orphanCreate == Left(AppError.ProviderNotFound(orphan.providerId.value.toString)),
          inserted,
          !insertedAgain,
          !duplicateInsert,
          priced == first.copy(pricing = prices, updatedAt = now.plusSeconds(60)),
          cleared.pricing.isEmpty,
          missing == Left(AppError.ModelNotFound(unknown.value.toString)),
          byIdentifier.contains(cleared),
          own.map(_.modelIdentifier) == List("Contract-Z", "contract-a", "contract-model"),
          keys == keys.sorted
        )
      },
      test("providers are unique by ID and slug, found by slug and listed by slug") {
        val sameSlug =
          provider.copy(id = ProviderId(DeterministicUuid.from("contract:provider-copy")))
        val sameId = provider.copy(slug = "contract-provider-renamed")
        for
          providers <- ZIO.service[ProviderRepository]
          inserted <- providers.insertIfAbsent(provider)
          insertedAgain <- providers.insertIfAbsent(provider)
          slugTaken <- providers.insertIfAbsent(sameSlug)
          idTaken <- providers.insertIfAbsent(sameId)
          bySlug <- providers.findBySlug(provider.slug)
          byId <- providers.findById(provider.id)
          slugs <- providers.list.map(_.map(_.slug))
        yield assertTrue(
          inserted,
          !insertedAgain,
          !slugTaken,
          !idTaken,
          bySlug.contains(provider),
          byId.contains(provider),
          slugs == slugs.sorted,
          slugs.count(_.startsWith("contract-provider")) == 1
        )
      }
    ).provideLayer(repositories)
