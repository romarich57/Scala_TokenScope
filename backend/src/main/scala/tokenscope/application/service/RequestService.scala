package tokenscope.application.service

import java.time.Instant
import tokenscope.application.repository.*
import tokenscope.domain.error.AppError
import tokenscope.domain.model.*
import tokenscope.domain.pricing.CostCalculator
import tokenscope.domain.validation.*
import zio.{Clock, IO, Random, URLayer, ZIO, ZLayer}

final class RequestService(
    requests: AIRequestRepository,
    projects: ProjectRepository,
    models: ModelRepository,
    providers: ProviderRepository
):
  def create(raw: CreateRequestInput): IO[AppError, RequestView] =
    for
      valid <- ZIO.fromEither(RequestValidation.create(raw))
      association <- resolve(valid.data)
      id <- valid.id.fold(Random.nextUUID.map(RequestId(_)))(ZIO.succeed(_))
      now <- Clock.instant
      request = record(valid.data, association.model, id, valid.source, now)
      stored <- requests.create(request)
    yield association.view(stored)

  def get(id: RequestId): IO[AppError, RequestView] =
    requests.findViewById(id).someOrFail(AppError.RequestNotFound(id))

  def list(filters: RequestFilters, page: PageRequest): IO[AppError, Page[RequestView]] =
    requests.list(filters, page)

  def update(id: RequestId, raw: UpdateRequestInput): IO[AppError, RequestView] =
    for
      existing <- requests.findById(id).someOrFail(AppError.RequestNotFound(id))
      valid <- ZIO.fromEither(RequestValidation.update(raw))
      association <- resolve(valid.data)
      now <- Clock.instant
      // Editing the same model must not introduce a more recent price into history.
      price =
        if existing.modelId == association.model.id then existing.pricing
        else association.model.pricing
      changed = existing.copy(
        projectId = association.project.id,
        modelId = association.model.id,
        usage = valid.data.usage,
        pricing = price,
        costUsd = CostCalculator.computeCost(valid.data.usage, price),
        latencyMs = valid.data.latencyMs,
        status = valid.data.status,
        occurredAt = valid.data.occurredAt,
        updatedAt = now
      )
      stored <- requests.update(changed, valid.expectedVersion)
    yield association.view(stored)

  def delete(id: RequestId, expectedVersion: Long): IO[AppError, Unit] =
    requests.delete(id, expectedVersion)

  private def record(
      data: RequestData,
      model: Model,
      id: RequestId,
      source: RequestSource,
      now: Instant
  ): AIRequest =
    AIRequest(
      id,
      data.projectId,
      model.id,
      data.usage,
      model.pricing,
      CostCalculator.computeCost(data.usage, model.pricing),
      data.latencyMs,
      data.status,
      source,
      data.occurredAt,
      now,
      now,
      1
    )

  private def resolve(data: RequestData): IO[AppError, Association] =
    // These reads are safe outside the write: projects and models cannot be deleted.
    for
      project <- projects
        .findById(data.projectId)
        .someOrFail(AppError.ProjectNotFound(data.projectId))
      resolved <- resolveModel(data.model)
    yield Association(project, resolved._1, resolved._2)

  private def resolveModel(ref: ModelRef): IO[AppError, (Model, Provider)] =
    ref match
      case ModelRef.ById(id) =>
        for
          model <- models.findById(id).someOrFail(AppError.ModelNotFound(id.value.toString))
          provider <- providers
            .findById(model.providerId)
            .someOrFail(AppError.ProviderNotFound(model.providerId.value.toString))
        yield (model, provider)
      case ModelRef.ByIdentifier(slug, identifier) =>
        val unknown = AppError.ModelNotFound(s"$slug/$identifier")
        for
          provider <- providers.findBySlug(slug).someOrFail(unknown)
          model <- models.findByIdentifier(provider.id, identifier).someOrFail(unknown)
        yield (model, provider)

  private final case class Association(project: Project, model: Model, provider: Provider):
    def view(request: AIRequest): RequestView =
      RequestView(
        request,
        project.name,
        provider.id,
        provider.slug,
        provider.name,
        model.modelIdentifier,
        model.name
      )

object RequestService:
  val layer: URLayer[
    AIRequestRepository & ProjectRepository & ModelRepository & ProviderRepository,
    RequestService
  ] =
    ZLayer.fromFunction(new RequestService(_, _, _, _))
