package tokenscope.infrastructure.persistence.memory

import tokenscope.domain.error.AppError
import zio.{IO, Ref, ZIO}

private[memory] object StoreWrites:
  def atomic[A](state: Ref[Store])(
      write: Store => Either[AppError, (A, Store)]
  ): IO[AppError, A] =
    // Ref may reevaluate the pure transition after contention. A rejected write leaves the snapshot intact.
    state
      .modify { current =>
        write(current) match
          case Right((value, next)) => (Right(value), next)
          case Left(error)          => (Left(error), current)
      }
      .flatMap(result => ZIO.fromEither(result))
