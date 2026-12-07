package tokenscope.application.demo

import tokenscope.application.catalog.DefaultCatalog
import tokenscope.application.repository.*
import tokenscope.domain.error.AppError
import tokenscope.domain.model.*
import tokenscope.domain.pricing.CostCalculator
import zio.{Chunk, Clock, IO, URLayer, ZIO, ZLayer}

final case class DemoLoadReport(
    projectsCreated: Int,
    modelsCreated: Int,
    requestsInserted: Int,
    requestsSkipped: Int
)

/** Loads the demonstration dataset into the authenticated user's account, on explicit request only
  * (PRD FR-09), never at startup. Rows and projects use fixed UUIDs derived from the user, and
  * models fixed UUIDs, so loading twice inserts nothing the second time.
  */
final class DemoService(
    projects: ProjectRepository,
    models: ModelRepository,
    providers: ProviderRepository,
    requests: AIRequestRepository
):
  def load(userId: UserId): IO[AppError, DemoLoadReport] =
    for
      now <- Clock.instant
      demo = DemoDataset.generate(userId, now)
      projectInsertions <- ZIO.foreach(demo.projects)(projects.insertIfAbsent)
      persistedProjects <- projects
        .list(userId)
        .map(
          _.iterator.map(project => project.slug -> project.id).toMap
        )
      projectIds <- ZIO
        .foreach(demo.projects)(project =>
          ZIO
            .fromOption(persistedProjects.get(project.slug))
            .orElseFail(AppError.ProjectNotFound(project.id))
            .map(project.id -> _)
        )
        .map(_.toMap)
      owners <- ZIO
        .foreach(DefaultCatalog.providers(now))(provider =>
          providers
            .findBySlug(provider.slug)
            .someOrFail(AppError.ProviderNotFound(provider.slug))
            .map(stored => provider.id -> stored.id)
        )
        .map(_.toMap)
      modelInsertions <- ZIO.foreach(demo.models)(model =>
        models.insertIfAbsent(model.copy(providerId = owners(model.providerId)))
      )
      savedModels <- ZIO
        .foreach(DefaultCatalog.models(now) ++ demo.models) { model =>
          models
            .findByIdentifier(owners(model.providerId), model.modelIdentifier)
            .someOrFail(AppError.ModelNotFound(model.modelIdentifier))
            .map(model.id -> _)
        }
        .map(_.toMap)
      // Use the canonical rows returned by storage and respect any edited catalogue pricing.
      rows = demo.requests.map { row =>
        val model = savedModels(row.modelId)
        row.copy(
          projectId = projectIds(row.projectId),
          modelId = model.id,
          pricing = model.pricing,
          costUsd = CostCalculator.computeCost(row.usage, model.pricing)
        )
      }
      inserted <- requests.insertAllIgnoringDuplicates(Chunk.fromIterable(rows))
    yield DemoLoadReport(
      projectInsertions.count(identity),
      modelInsertions.count(identity),
      inserted,
      rows.size - inserted
    )

object DemoService:
  val layer: URLayer[
    ProjectRepository & ModelRepository & ProviderRepository & AIRequestRepository,
    DemoService
  ] =
    ZLayer.fromFunction(new DemoService(_, _, _, _))
