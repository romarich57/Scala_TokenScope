package tokenscope.application.service

import tokenscope.application.repository.ProviderRepository
import tokenscope.domain.error.AppError
import tokenscope.domain.model.Provider
import zio.{IO, URLayer, ZLayer}

final class ProviderService(providers: ProviderRepository):
  def list: IO[AppError, List[Provider]] = providers.list

object ProviderService:
  val layer: URLayer[ProviderRepository, ProviderService] =
    ZLayer.fromFunction(new ProviderService(_))
