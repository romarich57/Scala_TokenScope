package tokenscope.application.repository

import tokenscope.domain.error.AppError
import tokenscope.domain.model.*
import zio.{Chunk, IO}

/** Storage of consumptions. The memory and PostgreSQL implementations pass the same contract tests.
  * Every method is atomic: concurrent callers never observe or produce a partial write.
  */
trait AIRequestRepository:
  /** Fails with `DuplicateRequest` if the UUID exists, or with a not-found error for a missing
    * project or model.
    */
  def create(request: AIRequest): IO[AppError, AIRequest]
  def findById(userId: UserId, id: RequestId): IO[AppError, Option[AIRequest]]
  def findViewById(userId: UserId, id: RequestId): IO[AppError, Option[RequestView]]

  /** One page and the total count of matching rows for the user, both from the same snapshot. */
  def list(
      userId: UserId,
      filters: RequestFilters,
      page: PageRequest
  ): IO[AppError, Page[RequestView]]

  /** At most `maxRows` matching rows for the user, in no particular order. */
  def findViews(
      userId: UserId,
      filters: RequestFilters,
      maxRows: Int
  ): IO[AppError, List[RequestView]]

  /** Optimistic locking: replaces the row only if it belongs to `userId` and its version is
    * `expectedVersion`, and returns it with the version incremented by the repository. `source` and
    * `createdAt` are kept from the stored row. Fails with `VersionConflict` or `RequestNotFound`.
    */
  def update(userId: UserId, request: AIRequest, expectedVersion: Long): IO[AppError, AIRequest]

  /** Deletes the row only if it belongs to `userId` and its version is `expectedVersion`; same
    * errors as `update`.
    */
  def delete(userId: UserId, id: RequestId, expectedVersion: Long): IO[AppError, Unit]

  /** Inserts the rows whose UUID is new and returns how many were inserted. All or nothing: a
    * missing project or model rejects the whole batch.
    */
  def insertAllIgnoringDuplicates(requests: Chunk[AIRequest]): IO[AppError, Int]
