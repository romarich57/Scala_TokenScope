package tokenscope.application.service

import tokenscope.application.repository.{ModelRepository, ProviderRepository}
import tokenscope.domain.error.AppError
import tokenscope.domain.model.{Model, ModelId, Provider, ProviderId}
import tokenscope.domain.validation.{ModelValidation, PricingInput}
import zio.{Clock, IO, Random, URLayer, ZIO, ZLayer}

/** A model with its provider slug, as the catalogue endpoints return it. */
final case class CatalogModel(model: Model, providerSlug: String)

/** Catalogue of models. Changing a model's prices only affects consumptions recorded afterwards,
  * because each consumption keeps its own copy of the prices.
  */
final class ModelService(models: ModelRepository, providers: ProviderRepository):
  def list(providerId: Option[ProviderId]): IO[AppError, List[CatalogModel]] =
    for
      found <- models.list(providerId)
      catalog <- providers.list
      byId = catalog.iterator.map(provider => provider.id -> provider.slug).toMap
      // Read models first: every model's provider exists and cannot have been removed.
      result <- ZIO.foreach(found)(model =>
        ZIO
          .fromOption(byId.get(model.providerId))
          .orElseFail(AppError.ProviderNotFound(model.providerId.value.toString))
          .map(slug => CatalogModel(model, slug))
      )
    yield result

  def create(
      providerId: String,
      name: String,
      modelIdentifier: String,
      rawPricing: Option[PricingInput]
  ): IO[AppError, CatalogModel] =
    for
      data <- ZIO.fromEither(
        ModelValidation.validate(providerId, name, modelIdentifier, rawPricing)
      )
      owner <- provider(data.providerId)
      uuid <- Random.nextUUID
      now <- Clock.instant
      model <- models.create(
        Model(ModelId(uuid), owner.id, data.name, data.modelIdentifier, data.pricing, now, now)
      )
    yield CatalogModel(model, owner.slug)

  def updatePricing(id: ModelId, rawPricing: Option[PricingInput]): IO[AppError, CatalogModel] =
    for
      pricing <- ZIO.fromEither(ModelValidation.validatePricing(rawPricing))
      now <- Clock.instant
      updated <- models.updatePricing(id, pricing, now)
      owner <- provider(updated.providerId)
    yield CatalogModel(updated, owner.slug)

  private def provider(id: ProviderId): IO[AppError, Provider] =
    providers.findById(id).someOrFail(AppError.ProviderNotFound(id.value.toString))

object ModelService:
  val layer: URLayer[ModelRepository & ProviderRepository, ModelService] =
    ZLayer.fromFunction(new ModelService(_, _))
