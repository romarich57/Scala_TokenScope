package tokenscope.api.dto

import tokenscope.application.demo.DemoLoadReport
import tokenscope.application.service.CatalogModel
import tokenscope.domain.model.{ModelPricing, Project, Provider}
import tokenscope.domain.validation.PricingInput
import zio.schema.{Schema, derived}
import zio.schema.annotation.optionalField

/** Amounts are sent as JSON strings: a JSON number may be read as a binary float by a client and
  * lose precision. Costs keep their 12 decimals; prices drop trailing zeros.
  */
private[api] object WireNumbers:
  def cost(value: BigDecimal): String = value.setScale(12).bigDecimal.toPlainString
  def plain(value: BigDecimal): String = value.bigDecimal.stripTrailingZeros.toPlainString

final case class ProjectBody(
    name: String,
    @optionalField slug: Option[String] = None,
    @optionalField description: Option[String] = None
) derives Schema
final case class ProjectResponse(
    id: String,
    name: String,
    slug: String,
    description: Option[String],
    localPath: Option[String],
    createdAt: String
) derives Schema

object ProjectResponse:
  def from(project: Project): ProjectResponse =
    ProjectResponse(
      project.id.value.toString,
      project.name,
      project.slug,
      project.description,
      project.localPath,
      project.createdAt.toString
    )

final case class ProviderResponse(id: String, slug: String, name: String, createdAt: String)
    derives Schema

object ProviderResponse:
  def from(provider: Provider): ProviderResponse =
    ProviderResponse(
      provider.id.value.toString,
      provider.slug,
      provider.name,
      provider.createdAt.toString
    )

final case class PricingBody(
    @optionalField inputPricePerMillion: Option[String] = None,
    @optionalField outputPricePerMillion: Option[String] = None,
    @optionalField cacheReadPricePerMillion: Option[String] = None,
    @optionalField cacheWritePricePerMillion: Option[String] = None
) derives Schema:
  def toInput: PricingInput =
    PricingInput(
      inputPricePerMillion,
      outputPricePerMillion,
      cacheReadPricePerMillion,
      cacheWritePricePerMillion
    )

final case class PricingResponse(
    inputPricePerMillion: String,
    outputPricePerMillion: String,
    cacheReadPricePerMillion: Option[String],
    cacheWritePricePerMillion: Option[String]
) derives Schema

object PricingResponse:
  def from(price: ModelPricing): PricingResponse =
    PricingResponse(
      WireNumbers.plain(price.inputPricePerMillion),
      WireNumbers.plain(price.outputPricePerMillion),
      price.cacheReadPricePerMillion.map(WireNumbers.plain),
      price.cacheWritePricePerMillion.map(WireNumbers.plain)
    )

final case class ModelBody(
    providerId: String,
    name: String,
    modelIdentifier: String,
    @optionalField pricing: Option[PricingBody] = None
) derives Schema
final case class PricingPatch(pricing: Option[PricingBody]) derives Schema

final case class ModelResponse(
    id: String,
    providerId: String,
    providerSlug: String,
    name: String,
    modelIdentifier: String,
    pricing: Option[PricingResponse],
    createdAt: String,
    updatedAt: String
) derives Schema

object ModelResponse:
  def from(entry: CatalogModel): ModelResponse =
    val model = entry.model
    ModelResponse(
      model.id.value.toString,
      model.providerId.value.toString,
      entry.providerSlug,
      model.name,
      model.modelIdentifier,
      model.pricing.map(PricingResponse.from),
      model.createdAt.toString,
      model.updatedAt.toString
    )

final case class DemoResponse(
    projectsCreated: Int,
    modelsCreated: Int,
    requestsInserted: Int,
    requestsSkipped: Int
) derives Schema

object DemoResponse:
  def from(report: DemoLoadReport): DemoResponse =
    DemoResponse(
      report.projectsCreated,
      report.modelsCreated,
      report.requestsInserted,
      report.requestsSkipped
    )
