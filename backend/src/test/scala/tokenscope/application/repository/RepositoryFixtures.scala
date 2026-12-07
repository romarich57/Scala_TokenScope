package tokenscope.application.repository

import java.time.Instant
import tokenscope.domain.error.AppError
import tokenscope.domain.model.*
import zio.{IO, ZIO}

object RepositoryFixtures:
  type Repositories =
    AuthRepository & AIRequestRepository & ProjectRepository & ModelRepository & ProviderRepository

  val now: Instant = Instant.parse("2026-12-04T10:00:00Z")
  val testUser: User = User(
    UserId(DeterministicUuid.from("contract:user")),
    "contract-user",
    "secret",
    "tok_contract_user",
    now
  )
  val userId: UserId = testUser.id
  val otherUser: User = User(
    UserId(DeterministicUuid.from("contract:other-user")),
    "contract-other-user",
    "secret",
    "tok_contract_other_user",
    now
  )

  val project: Project = Project(
    ProjectId(DeterministicUuid.from("contract:project")),
    userId,
    "Test",
    "contract-project",
    None,
    None,
    now
  )
  val provider: Provider = Provider(
    ProviderId(DeterministicUuid.from("contract:provider")),
    "Test provider",
    "contract-provider",
    now
  )
  val model: Model = Model(
    ModelId(DeterministicUuid.from("contract:model")),
    provider.id,
    "Test model",
    "contract-model",
    None,
    now,
    now
  )

  def request(key: String): AIRequest =
    AIRequest(
      RequestId(DeterministicUuid.from(s"contract:request:$key")),
      userId,
      project.id,
      model.id,
      Some(TokenUsage(10, 5, 0, 0)),
      None,
      None,
      None,
      RequestStatus.Success,
      RequestSource.External,
      now,
      now,
      now,
      1
    )

  def ensure(user: User): ZIO[AuthRepository, AppError, User] =
    ZIO.serviceWithZIO[AuthRepository] { auth =>
      auth.findById(user.id).flatMap {
        case Some(existing) => ZIO.succeed(existing)
        case None           => auth.create(user)
      }
    }

  val ensureUser: ZIO[AuthRepository, AppError, User] = ensure(testUser)

  val seed: ZIO[Repositories, AppError, AIRequestRepository] =
    for
      _ <- ensureUser
      providers <- ZIO.service[ProviderRepository]
      models <- ZIO.service[ModelRepository]
      projects <- ZIO.service[ProjectRepository]
      requests <- ZIO.service[AIRequestRepository]
      _ <- providers.insertIfAbsent(provider)
      _ <- models.insertIfAbsent(model)
      _ <- projects.insertIfAbsent(project)
    yield requests

  def simultaneous[A, E, B](values: List[A])(run: A => IO[E, B]): IO[E, List[B]] =
    ZIO
      .when(values.nonEmpty) {
        for
          left <- zio.Ref.make(values.size)
          ready <- zio.Promise.make[Nothing, Unit]
          go <- zio.Promise.make[Nothing, Unit]
          workers <- ZIO
            .foreachPar(values) { value =>
              left.updateAndGet(_ - 1).flatMap(n => ready.succeed(()).when(n == 0)) *>
                go.await *> run(value)
            }
            .fork
          _ <- ready.await
          _ <- go.succeed(())
          result <- workers.join
        yield result
      }
      .map(_.getOrElse(Nil))
