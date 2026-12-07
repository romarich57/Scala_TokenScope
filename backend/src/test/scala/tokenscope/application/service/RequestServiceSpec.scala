package tokenscope.application.service

import java.time.Instant
import java.util.UUID
import tokenscope.application.catalog.{CatalogSeeder, DefaultCatalog}
import tokenscope.application.repository.RepositoryFixtures
import tokenscope.domain.error.AppError
import tokenscope.domain.model.*
import tokenscope.domain.validation.{CreateRequestInput, PricingInput, UpdateRequestInput}
import tokenscope.infrastructure.persistence.memory.MemoryRepositorySpec
import zio.ZIO
import zio.test.*

object RequestServiceSpec extends ZIOSpecDefault:
  private val now = Instant.parse("2026-12-04T11:00:00Z")
  private val userId = RepositoryFixtures.userId
  private val opus = DefaultCatalog.modelId("anthropic", "claude-opus-5-5")
  private val sonnet = DefaultCatalog.modelId("anthropic", "claude-sonnet-5-5")
  private val generated = UUID.fromString("c0065b07-ff68-4ff1-931a-704852a73c02")
  private val input = CreateRequestInput(
    RepositoryFixtures.project.id.value.toString,
    "SUCCESS",
    "EXTERNAL",
    now.toString,
    modelId = Some(opus.value.toString),
    inputTokens = Some(1000L),
    outputTokens = Some(500L)
  )

  private def edit(model: ModelId, version: Long): UpdateRequestInput =
    UpdateRequestInput(
      input.projectId,
      "ERROR",
      now.minusSeconds(5).toString,
      version.toString,
      modelId = Some(model.value.toString),
      inputTokens = Some(1000L),
      outputTokens = Some(250L)
    )

  def spec = suite("Request and catalogue services")(
    test("creates by UUID and provider/identifier using the supplied clock and random UUID") {
      val clientId = DeterministicUuid.from("client:request")
      for
        _ <- TestClock.setTime(now)
        _ <- TestRandom.feedUUIDs(generated)
        _ <- RepositoryFixtures.seed
        _ <- CatalogSeeder.seed
        service <- ZIO.service[RequestService]
        first <- service.create(userId, input)
        second <- service.create(
          userId,
          input.copy(
            id = Some(clientId.toString),
            modelId = None,
            provider = Some("anthropic"),
            model = Some("claude-opus-5-5")
          )
        )
        saved <- service.get(userId, second.request.id)
      yield assertTrue(
        first.request.id.value == generated,
        second.request.id.value == clientId,
        first.request.createdAt == now,
        first.request.updatedAt == now,
        first.request.version == 1,
        first.request.costUsd.contains(BigDecimal("0.014000000000")),
        second.providerSlug == "anthropic",
        second.request.modelId == opus,
        saved == second
      )
    },
    test("rejects unknown projects and model references and does not create missing models") {
      val missing = ProjectId(DeterministicUuid.from("missing:project"))
      val badModel = ModelId(DeterministicUuid.from("missing:model"))
      for
        _ <- RepositoryFixtures.seed
        _ <- CatalogSeeder.seed
        service <- ZIO.service[RequestService]
        projects <- service.create(userId, input.copy(projectId = missing.value.toString)).either
        byId <- service.create(userId, input.copy(modelId = Some(badModel.value.toString))).either
        named <- service
          .create(
            userId,
            input.copy(modelId = None, provider = Some("openai"), model = Some("unknown"))
          )
          .either
        owner <- service
          .create(
            userId,
            input.copy(modelId = None, provider = Some("unknown"), model = Some("unspecified"))
          )
          .either
      yield assertTrue(
        projects == Left(AppError.ProjectNotFound(missing)),
        byId == Left(AppError.ModelNotFound(badModel.value.toString)),
        named == Left(AppError.ModelNotFound("openai/unknown")),
        owner == Left(AppError.ModelNotFound("unknown/unspecified"))
      )
    },
    test(
      "preserves historical charges for edits of the same model and adopts a new model's current rates"
    ) {
      val current = Some(PricingInput(Some("10"), Some("50")))
      val newRates = Some(PricingInput(Some("3"), Some("12")))
      val updatedAt = now.plusSeconds(60)
      for
        _ <- TestClock.setTime(now)
        _ <- TestRandom.feedUUIDs(generated)
        _ <- RepositoryFixtures.seed
        _ <- CatalogSeeder.seed
        service <- ZIO.service[RequestService]
        models <- ZIO.service[ModelService]
        original <- service.create(userId, input)
        _ <- TestClock.setTime(updatedAt)
        _ <- models.updatePricing(opus, current)
        target <- models.updatePricing(sonnet, newRates)
        unchanged <- service.get(userId, original.request.id)
        same <- service.update(userId, original.request.id, edit(opus, 1))
        changed <- service.update(userId, original.request.id, edit(sonnet, 2))
      yield assertTrue(
        unchanged == original,
        same.request.pricing == original.request.pricing,
        same.request.costUsd.contains(BigDecimal("0.009000000000")),
        same.request.version == 2,
        changed.request.pricing == target.model.pricing,
        changed.request.costUsd.contains(BigDecimal("0.006000000000")),
        changed.request.id == original.request.id,
        changed.request.source == RequestSource.External,
        changed.request.createdAt == now,
        changed.request.updatedAt == updatedAt,
        changed.request.version == 3
      )
    },
    test(
      "creates projects and models, rejects duplicate slugs and identifiers, and clears prices"
    ) {
      val provider = DefaultCatalog.providerId("openai")
      val modelUuid = DeterministicUuid.from("user:model")
      val duplicateProjectUuid = DeterministicUuid.from("duplicate:project")
      val duplicateModelUuid = DeterministicUuid.from("duplicate:model")
      for
        _ <- TestClock.setTime(now)
        _ <- TestRandom.feedUUIDs(generated, duplicateProjectUuid, modelUuid, duplicateModelUuid)
        _ <- RepositoryFixtures.ensureUser
        _ <- CatalogSeeder.seed
        projects <- ZIO.service[ProjectService]
        models <- ZIO.service[ModelService]
        project <- projects.create(userId, "Équipe IA", None, None)
        duplicateProject <- projects.create(userId, "Equipe IA", None, None).either
        model <- models.create(
          provider.value.toString,
          "Example",
          "custom",
          Some(PricingInput(Some("1"), Some("4")))
        )
        duplicateModel <- models.create(provider.value.toString, "Other", "custom", None).either
        cleared <- models.updatePricing(model.model.id, None)
        list <- models.list(Some(provider))
      yield assertTrue(
        project.id.value == generated,
        project.slug == "equipe-ia",
        duplicateProject == Left(AppError.DuplicateProject("equipe-ia")),
        model.model.id.value == modelUuid,
        model.model.pricing.isDefined,
        duplicateModel == Left(AppError.DuplicateModel(provider, "custom")),
        cleared.model.pricing.isEmpty,
        list == List(cleared),
        cleared.providerSlug == "openai"
      )
    }
  ).provideSomeLayer[TestEnvironment](
    MemoryRepositorySpec.repositories >+> (RequestService.layer ++ ProjectService.layer ++ ModelService.layer)
  )
