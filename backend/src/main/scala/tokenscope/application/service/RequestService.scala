package tokenscope.application.service

import java.time.Instant
import tokenscope.application.repository.*
import tokenscope.domain.error.AppError
import tokenscope.domain.model.*
import tokenscope.domain.pricing.CostCalculator
import tokenscope.domain.validation.*
import zio.{Clock, IO, Random, URLayer, ZIO, ZLayer}

/** Use cases of a consumption: validate the raw input, resolve its project and model, copy the
  * model's current prices, compute the cost, then delegate the atomic write to the repository.
  */
final class RequestService(
    requests: AIRequestRepository,
    projects: ProjectRepository,
    models: ModelRepository,
    providers: ProviderRepository
):
  def create(userId: UserId, raw: CreateRequestInput): IO[AppError, RequestView] =
    for
      valid <- ZIO.fromEither(RequestValidation.create(raw))
      association <- resolve(userId, valid.data)
      // A client-supplied UUID makes retries idempotent: a repeated POST gets 409, not a duplicate.
      id <- valid.id.fold(Random.nextUUID.map(RequestId(_)))(ZIO.succeed(_))
      now <- Clock.instant
      request = record(userId, valid.data, association.model, id, valid.source, now)
      stored <- requests.create(request)
    yield association.view(stored)

  def get(userId: UserId, id: RequestId): IO[AppError, RequestView] =
    requests.findViewById(userId, id).someOrFail(AppError.RequestNotFound(id))

  def list(
      userId: UserId,
      filters: RequestFilters,
      page: PageRequest
  ): IO[AppError, Page[RequestView]] =
    requests.list(userId, filters, page)

  def update(userId: UserId, id: RequestId, raw: UpdateRequestInput): IO[AppError, RequestView] =
    for
      // This read may already be stale when the write happens. That is safe: `requests.update`
      // re-checks `expectedVersion` atomically and rejects the write if the row has changed.
      existing <- requests.findById(userId, id).someOrFail(AppError.RequestNotFound(id))
      valid <- ZIO.fromEither(RequestValidation.update(raw))
      association <- resolve(userId, valid.data)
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
      stored <- requests.update(userId, changed, valid.expectedVersion)
    yield association.view(stored)

  def delete(userId: UserId, id: RequestId, expectedVersion: Long): IO[AppError, Unit] =
    requests.delete(userId, id, expectedVersion)

  // The model's prices are copied into the consumption: a later price change in the catalogue never
  // alters the cost of past consumptions (PRD FR-05).
  private def record(
      userId: UserId,
      data: RequestData,
      model: Model,
      id: RequestId,
      source: RequestSource,
      now: Instant
  ): AIRequest =
    AIRequest(
      id,
      userId,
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

  private def resolve(userId: UserId, data: RequestData): IO[AppError, Association] =
    // These reads are safe outside the write: projects and models cannot be deleted.
    for
      project <- projects
        .findById(userId, data.projectId)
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
