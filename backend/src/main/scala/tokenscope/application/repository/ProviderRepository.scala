package tokenscope.application.repository

import tokenscope.domain.error.AppError
import tokenscope.domain.model.{Provider, ProviderId}
import zio.IO

/** Storage of providers, unique by ID and slug. Providers come from the catalogue only. */
trait ProviderRepository:
  def list: IO[AppError, List[Provider]]
  def findById(id: ProviderId): IO[AppError, Option[Provider]]
  def findBySlug(slug: String): IO[AppError, Option[Provider]]
  def insertIfAbsent(provider: Provider): IO[AppError, Boolean]
