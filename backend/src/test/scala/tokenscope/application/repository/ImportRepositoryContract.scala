package tokenscope.application.repository

import tokenscope.domain.error.AppError
import tokenscope.domain.model.ModelPricing
import zio.{ZIO, ZLayer}
import zio.test.*
import RepositoryFixtures.*

object ImportRepositoryContract:
  def spec[E >: AppError](repositories: ZLayer[Any, E, Repositories]): Spec[TestEnvironment, E] =
    suite("Import repository contract")(
      test(
        "H: 50 callers for one path get one project, while other paths get unique suffixed slugs"
      ) {
        val path = "/work/one/shared"
        val other = "/work/two/shared"
        for
          _ <- ensureUser
          projects <- ZIO.service[ProjectRepository]
          results <- simultaneous(List.fill(50)(path))(p =>
            projects.findOrCreateByPath(userId, p, "Shared", now)
          )
          second <- projects.findOrCreateByPath(userId, other, "Shared", now)
          again <- projects.findOrCreateByPath(userId, other, "Different name", now)
          all <- projects.list(userId)
        yield assertTrue(
          results.count(_.created) == 1,
          results.map(_.value.id).toSet.size == 1,
          results.forall(_.value.localPath.contains(path)),
          second.created,
          second.value.slug == "shared-2",
          !again.created,
          second.value == again.value,
          all.flatMap(_.localPath).toSet == Set(path, other)
        )
      },
      test("allocates different slugs for concurrent creation of projects with the same name") {
        for
          _ <- ensureUser
          projects <- ZIO.service[ProjectRepository]
          results <- simultaneous(List("/one/same", "/two/same", "/three/same"))(
            projects.findOrCreateByPath(userId, _, "Same", now)
          )
        yield assertTrue(
          results.forall(_.created),
          results.map(_.value.slug).toSet == Set("same", "same-2", "same-3")
        )
      },
      test("gives each user their own project for the same working directory") {
        val path = "/work/shared-by-two-users"
        for
          _ <- ensureUser
          _ <- ensure(otherUser)
          projects <- ZIO.service[ProjectRepository]
          mine <- projects.findOrCreateByPath(userId, path, "Two users", now)
          theirs <- projects.findOrCreateByPath(otherUser.id, path, "Two users", now)
          mineAgain <- projects.findOrCreateByPath(userId, path, "Two users", now)
          myList <- projects.list(userId)
          theirList <- projects.list(otherUser.id)
        yield assertTrue(
          mine.created,
          theirs.created,
          mine.value.id != theirs.value.id,
          mine.value.slug == theirs.value.slug,
          mineAgain.value == mine.value,
          myList.contains(mine.value) && !myList.contains(theirs.value),
          theirList.contains(theirs.value) && !theirList.contains(mine.value)
        )
      },
      test("finds concurrently discovered models and preserves already configured prices") {
        val identifier = "test-import-model"
        val pricing = Some(ModelPricing(BigDecimal("1"), BigDecimal("2"), None, None))
        for
          _ <- seed
          models <- ZIO.service[ModelRepository]
          created <- simultaneous(List.fill(20)(identifier))(
            models.findOrCreate(provider.id, _, now)
          )
          id <- ZIO
            .fromOption(created.headOption.map(_.value.id))
            .orElseFail(AppError.ModelNotFound(identifier))
          _ <- models.updatePricing(id, pricing, now)
          again <- models.findOrCreate(provider.id, identifier, now)
        yield assertTrue(
          created.count(_.created) == 1,
          created.map(_.value.id).toSet == Set(id),
          created.forall(_.value.pricing.isEmpty),
          !again.created,
          again.value.id == id,
          again.value.pricing == pricing
        )
      }
    ).provideLayer(repositories)
