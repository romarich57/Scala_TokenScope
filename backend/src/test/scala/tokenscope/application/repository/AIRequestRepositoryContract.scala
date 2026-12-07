package tokenscope.application.repository

import tokenscope.domain.error.AppError
import tokenscope.domain.model.*
import zio.{Chunk, ZLayer}
import zio.test.*
import RepositoryFixtures.*

object AIRequestRepositoryContract:
  def spec[E >: AppError](repositories: ZLayer[Any, E, Repositories]): Spec[TestEnvironment, E] =
    suite("AIRequestRepository contract")(
      test("creates and reads a request and its joined view") {
        val row = request("read")
        for
          repo <- seed
          created <- repo.create(row)
          read <- repo.findById(userId, row.id)
          view <- repo.findViewById(userId, row.id)
        yield assertTrue(
          created == row,
          read.contains(row),
          view.contains(
            RequestView(
              row,
              project.name,
              provider.id,
              provider.slug,
              provider.name,
              model.modelIdentifier,
              model.name
            )
          )
        )
      },
      test("combines filters, sorts unknowns last and reports the full total on every page") {
        val first = request("first").copy(latencyMs = Some(2L))
        val second = request("second").copy(latencyMs = Some(3L))
        val unknown = request("unknown").copy(occurredAt = now.plusSeconds(1))
        val excluded = request("excluded").copy(occurredAt = now.plusSeconds(2))
        val filters = RequestFilters(
          providerId = Some(provider.id),
          status = Some(RequestStatus.Success),
          from = Some(now),
          to = Some(now.plusSeconds(2))
        )
        val query = PageRequest(1, 2, SortField.Latency, SortOrder.Desc)
        for
          repo <- seed
          _ <- repo.insertAllIgnoringDuplicates(Chunk(first, second, unknown, excluded))
          page1 <- repo.list(userId, filters, query)
          page2 <- repo.list(userId, filters, query.copy(page = 2))
          page3 <- repo.list(userId, filters, query.copy(page = 3))
          bounded <- repo.findViews(userId, filters, 2)
        yield assertTrue(
          page1.items.map(_.request.id) == List(second.id, first.id),
          page2.items.map(_.request.id) == List(unknown.id),
          page3.items.isEmpty,
          List(page1.total, page2.total, page3.total) == List(3L, 3L, 3L),
          bounded.size == 2,
          bounded.forall(_.request.id != excluded.id)
        )
      },
      test("rejects invalid references and duplicate UUIDs without changing stored data") {
        val row = request("duplicate")
        val missingProject = ProjectId(DeterministicUuid.from("contract:missing-project"))
        val missingModel = ModelId(DeterministicUuid.from("contract:missing-model"))
        for
          repo <- seed
          _ <- repo.create(row)
          duplicate <- repo.create(row.copy(latencyMs = Some(10L))).either
          badProject <- repo.create(request("bad-project").copy(projectId = missingProject)).either
          badModel <- repo.create(request("bad-model").copy(modelId = missingModel)).either
          read <- repo.findById(userId, row.id)
          all <- repo.findViews(userId, RequestFilters(), 10)
        yield assertTrue(
          duplicate == Left(AppError.DuplicateRequest(row.id)),
          badProject == Left(AppError.ProjectNotFound(missingProject)),
          badModel == Left(AppError.ModelNotFound(missingModel.value.toString)),
          read.contains(row),
          all.map(_.request) == List(row)
        )
      },
      test("keeps each user's requests private and rejects another user's project") {
        val row = request("private")
        val intruder = otherUser.id
        val foreign = request("foreign-project").copy(userId = intruder)
        for
          repo <- seed
          _ <- ensure(otherUser)
          _ <- repo.create(row)
          foreignProject <- repo.create(foreign).either
          foreignBatch <- repo.insertAllIgnoringDuplicates(Chunk(foreign)).either
          read <- repo.findById(intruder, row.id)
          view <- repo.findViewById(intruder, row.id)
          listed <- repo.list(
            intruder,
            RequestFilters(),
            PageRequest(1, 20, SortField.OccurredAt, SortOrder.Desc)
          )
          viewed <- repo.findViews(intruder, RequestFilters(), 10)
          updated <- repo.update(intruder, row.copy(latencyMs = Some(1L)), 1).either
          deleted <- repo.delete(intruder, row.id, 1).either
          kept <- repo.findById(userId, row.id)
        yield assertTrue(
          foreignProject == Left(AppError.ProjectNotFound(project.id)),
          foreignBatch == Left(AppError.ProjectNotFound(project.id)),
          read.isEmpty,
          view.isEmpty,
          listed.items.isEmpty && listed.total == 0,
          viewed.isEmpty,
          updated == Left(AppError.RequestNotFound(row.id)),
          deleted == Left(AppError.RequestNotFound(row.id)),
          kept.contains(row)
        )
      },
      test("increments the version on update and rejects stale updates and deletions") {
        val row = request("version")
        val changed = row.copy(latencyMs = Some(40), updatedAt = now.plusSeconds(1))
        val conflict = Left(AppError.VersionConflict(row.id, 1, 2))
        for
          repo <- seed
          _ <- repo.create(row)
          updated <- repo.update(userId, changed, 1)
          staleUpdate <- repo.update(userId, changed, 1).either
          staleDelete <- repo.delete(userId, row.id, 1).either
          afterConflict <- repo.findById(userId, row.id)
          _ <- repo.delete(userId, row.id, 2)
          afterDelete <- repo.findById(userId, row.id)
          deletedUpdate <- repo.update(userId, changed, 2).either
          deletedDelete <- repo.delete(userId, row.id, 2).either
          deletedView <- repo.findViewById(userId, row.id)
        yield assertTrue(
          updated == changed.copy(version = 2),
          staleUpdate == conflict,
          staleDelete == conflict,
          afterConflict.contains(updated),
          afterDelete.isEmpty,
          deletedUpdate == Left(AppError.RequestNotFound(row.id)),
          deletedDelete == Left(AppError.RequestNotFound(row.id)),
          deletedView.isEmpty
        )
      },
      test("inserts only new batch entries, retains originals and rolls back an invalid batch") {
        val first = request("batch-first")
        val second = request("batch-second")
        val third = request("batch-third")
        val missing = ProjectId(DeterministicUuid.from("contract:missing-batch-project"))
        val invalid = request("batch-invalid").copy(projectId = missing)
        for
          repo <- seed
          _ <- repo.create(first)
          inserted <- repo.insertAllIgnoringDuplicates(
            Chunk(first.copy(latencyMs = Some(50)), second, second)
          )
          repeated <- repo.insertAllIgnoringDuplicates(Chunk(first, second))
          rejected <- repo.insertAllIgnoringDuplicates(Chunk(third, invalid)).either
          initial <- repo.findById(userId, first.id)
          rolledBack <- repo.findById(userId, third.id)
          rows <- repo.findViews(userId, RequestFilters(), 10)
        yield assertTrue(
          inserted == 1,
          repeated == 0,
          rejected == Left(AppError.ProjectNotFound(missing)),
          initial.contains(first),
          rolledBack.isEmpty,
          rows.map(_.request.id).toSet == Set(first.id, second.id)
        )
      }
    ).provideLayer(repositories)
