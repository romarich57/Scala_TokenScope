package tokenscope.infrastructure.persistence.postgres

import tokenscope.application.repository.RepositoryFixtures.*
import tokenscope.domain.error.AppError
import tokenscope.domain.model.RequestFilters
import zio.ZIO
import zio.test.*

private[postgres] object PostgresConcurrency:
  def spec = suite("PostgreSQL request concurrency")(
    test("B: persists 1,000 parallel distinct inserts with a parallelism limit of 16") {
      val rows = (1 to 1000).toList.map(n => request(s"parallel-$n"))
      for
        repo <- seed
        _ <- ZIO.foreachParDiscard(rows)(repo.create).withParallelism(16)
        persisted <- repo.findViews(userId, RequestFilters(), 1001)
      yield assertTrue(
        persisted.size == 1000,
        persisted.map(_.request.id).toSet == rows.map(_.id).toSet
      )
    },
    test("C: the primary key selects one winner among 100 concurrent inserts") {
      val row = request("same")
      for
        repo <- seed
        results <- simultaneous(List.fill(100)(row))(repo.create(_).either)
        persisted <- repo.findViews(userId, RequestFilters(), 101)
      yield assertTrue(
        results.count(_.isRight) == 1,
        results.count(_ == Left(AppError.DuplicateRequest(row.id))) == 99,
        persisted.map(_.request) == List(row)
      )
    },
    test("D: exactly one concurrent update increments version 1 to 2") {
      val row = request("update")
      for
        repo <- seed
        _ <- repo.create(row)
        results <- simultaneous((1 to 20).toList) { n =>
          repo.update(userId, row.copy(latencyMs = Some(n.toLong)), 1).either
        }
        persisted <- repo.findById(userId, row.id)
      yield assertTrue(
        results.count(_.isRight) == 1,
        results.count(_ == Left(AppError.VersionConflict(row.id, 1, 2))) == 19,
        persisted.exists(updated => updated.version == 2 && results.contains(Right(updated)))
      )
    },
    test("F: conditional deletion and update cannot both win at the same version") {
      val row = request("race")
      for
        repo <- seed
        _ <- repo.create(row)
        results <- simultaneous(List(true, false)) { delete =>
          if delete then repo.delete(userId, row.id, 1).either
          else repo.update(userId, row.copy(latencyMs = Some(77)), 1).unit.either
        }
        persisted <- repo.findById(userId, row.id)
      yield assertTrue(
        results.count(_.isRight) == 1,
        if results.headOption.contains(Right(())) then
          persisted.isEmpty && results.contains(Left(AppError.RequestNotFound(row.id)))
        else
          persisted.exists(_.version == 2) && results.contains(
            Left(AppError.VersionConflict(row.id, 1, 2))
          )
      )
    }
  )
