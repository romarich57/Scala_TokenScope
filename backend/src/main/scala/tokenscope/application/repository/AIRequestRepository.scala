package tokenscope.application.repository

import tokenscope.domain.error.AppError
import tokenscope.domain.model.*
import zio.{Chunk, IO}

trait AIRequestRepository:
  def create(request: AIRequest): IO[AppError, AIRequest]
  def findById(id: RequestId): IO[AppError, Option[AIRequest]]
  def findViewById(id: RequestId): IO[AppError, Option[RequestView]]
  def list(filters: RequestFilters, page: PageRequest): IO[AppError, Page[RequestView]]
  def findViews(filters: RequestFilters, maxRows: Int): IO[AppError, List[RequestView]]
  def update(request: AIRequest, expectedVersion: Long): IO[AppError, AIRequest]
  def delete(id: RequestId, expectedVersion: Long): IO[AppError, Unit]
  def insertAllIgnoringDuplicates(requests: Chunk[AIRequest]): IO[AppError, Int]
