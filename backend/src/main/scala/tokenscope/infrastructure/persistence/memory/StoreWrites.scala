package tokenscope.infrastructure.persistence.memory

import tokenscope.domain.error.AppError
import zio.{IO, Ref, ZIO}

/** The single write path of the memory repositories. */
private[memory] object StoreWrites:
  /** Applies `write` atomically: the check and the update happen in one `Ref.modify`.
    *
    * `Ref.modify` reads the current snapshot, computes the transition, then publishes the new store
    * with a compare-and-set. If another fiber published first, the transition is run again on the
    * newer snapshot. A separate `get` followed by `set` would instead let two writers start from
    * the same snapshot, and the second `set` would silently erase the first write.
    *
    * Because the transition can be retried, `write` must be pure: no logging, clock or random value
    * inside it. A rejected write (`Left`) publishes the unchanged snapshot, so nothing is partially
    * applied.
    */
  def atomic[A](state: Ref[Store])(
      write: Store => Either[AppError, (A, Store)]
  ): IO[AppError, A] =
    state
      .modify { current =>
        write(current) match
          case Right((value, next)) => (Right(value), next)
          case Left(error)          => (Left(error), current)
      }
      .flatMap(result => ZIO.fromEither(result))
