package tokenscope.infrastructure.persistence.postgres

import java.sql.{
  SQLException,
  SQLNonTransientConnectionException,
  SQLRecoverableException,
  SQLTransientConnectionException
}
import org.postgresql.util.PSQLException
import tokenscope.domain.error.AppError
import tokenscope.domain.model.{AIRequest, Model, Project, User}

private[postgres] object SqlErrors:
  final case class RejectedWrite(reason: AppError, original: SQLException)
      extends RuntimeException(original)

  def onWrite[A](translate: SQLException => Option[AppError])(work: => A): A =
    try work
    catch
      case error: SQLException =>
        translate(error) match
          case Some(reason) => throw RejectedWrite(reason, error)
          case None         => throw error

  def unavailable(error: SQLException): Boolean =
    error match
      case _: SQLTransientConnectionException | _: SQLNonTransientConnectionException |
          _: SQLRecoverableException =>
        true
      case _ =>
        Option(error.getSQLState).exists(state =>
          state.startsWith("08") || state.startsWith("28") || state.startsWith("53") ||
            Set("57P01", "57P02", "57P03").contains(state)
        )

  def user(row: User)(error: SQLException): Option[AppError] =
    signature(error) match
      case Some(("23505", "users_username_key")) =>
        Some(AppError.DuplicateUsername(row.username))
      case _ => None

  def project(row: Project)(error: SQLException): Option[AppError] =
    signature(error) match
      case Some(
            (
              "23505",
              "projects_pkey" | "projects_slug_key" | "projects_user_id_slug_key" |
              "projects_local_path_key" | "projects_user_id_local_path_key"
            )
          ) =>
        Some(AppError.DuplicateProject(row.slug))
      case _ => None

  def model(row: Model)(error: SQLException): Option[AppError] =
    signature(error) match
      case Some(("23505", "models_pkey" | "models_provider_identifier_key")) =>
        Some(AppError.DuplicateModel(row.providerId, row.modelIdentifier))
      case Some(("23503", "models_provider_fk")) =>
        Some(AppError.ProviderNotFound(row.providerId.value.toString))
      case _ => None

  def request(row: AIRequest)(error: SQLException): Option[AppError] =
    signature(error) match
      case Some(("23505", "ai_requests_pkey"))       => Some(AppError.DuplicateRequest(row.id))
      case Some(("23503", "ai_requests_project_fk")) =>
        Some(AppError.ProjectNotFound(row.projectId))
      case Some(("23503", "ai_requests_model_fk")) =>
        Some(AppError.ModelNotFound(row.modelId.value.toString))
      case _ => None

  private def signature(error: SQLException): Option[(String, String)] =
    error match
      case error: PSQLException =>
        for
          state <- Option(error.getSQLState)
          server <- Option(error.getServerErrorMessage)
          constraint <- Option(server.getConstraint)
        yield (state, constraint)
      case _ => None