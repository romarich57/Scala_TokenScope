package tokenscope.application.catalog

import tokenscope.application.repository.{ModelRepository, ProviderRepository}
import tokenscope.domain.error.AppError
import zio.{Clock, ZIO}

object CatalogSeeder:
  val seed: ZIO[ProviderRepository & ModelRepository, AppError, Unit] =
    for
      providers <- ZIO.service[ProviderRepository]
      models <- ZIO.service[ModelRepository]
      now <- Clock.instant
      _ <- ZIO.foreachDiscard(DefaultCatalog.providers(now))(providers.insertIfAbsent)
      anthropic <- providers
        .findBySlug("anthropic")
        .someOrFail(AppError.ProviderNotFound("anthropic"))
      // The seed never replaces a row; even a concurrent startup leaves existing custom pricing intact.
      _ <- ZIO.foreachDiscard(DefaultCatalog.models(now))(model =>
        models.insertIfAbsent(model.copy(providerId = anthropic.id))
      )
    yield ()
