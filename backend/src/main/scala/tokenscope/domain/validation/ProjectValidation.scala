package tokenscope.domain.validation

import java.text.Normalizer
import java.text.Normalizer.Form.NFD
import java.util.Locale
import tokenscope.domain.error.AppError.Validation

final case class ValidProject(name: String, slug: String, description: Option[String])

object ProjectValidation:
  private val slugPattern = "[a-z0-9]+(-[a-z0-9]+)*".r

  def validate(
      name: String,
      slug: Option[String],
      description: Option[String]
  ): Either[Validation, ValidProject] =
    for
      validName <- validateName("name", name, maxLength = 100)
      validSlug <- validateSlug("slug", slug.getOrElse(deriveSlug(validName)))
      validDescription <- FieldParsers.optional(description) { value =>
        Either.cond(
          length(value) <= 1000,
          value,
          Validation("description", "Must be at most 1000 characters")
        )
      }
    yield ValidProject(validName, validSlug, validDescription)

  def deriveSlug(name: String): String =
    Normalizer
      .normalize(name.toLowerCase(Locale.ROOT), NFD)
      .replaceAll("\\p{M}+", "")
      .replaceAll("[^a-z0-9]+", "-")
      .stripPrefix("-")
      .stripSuffix("-")

  private[validation] def validateSlug(field: String, value: String): Either[Validation, String] =
    Either.cond(
      length(value) <= 100 && slugPattern.matches(value),
      value,
      Validation(
        field,
        "Must be a slug of at most 100 characters (lowercase letters, digits and hyphens)"
      )
    )

  private[validation] def validateName(
      field: String,
      raw: String,
      maxLength: Int
  ): Either[Validation, String] =
    val value = raw.strip()
    Either.cond(
      value.nonEmpty && length(value) <= maxLength,
      value,
      Validation(field, s"Must contain between 1 and $maxLength characters")
    )

  private[validation] def length(value: String): Int = value.codePointCount(0, value.length)
