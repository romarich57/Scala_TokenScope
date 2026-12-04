package tokenscope.domain.validation

import java.time.{Instant, LocalDate}
import java.time.ZoneOffset.UTC
import scala.util.Try
import tokenscope.domain.error.AppError.Validation

object FieldParsers:
  private val decimalPattern = "[0-9]+(?:\\.[0-9]+)?".r
  private val earliestUtc = LocalDate.MIN.atStartOfDay().toInstant(UTC)
  private val latestUtc = LocalDate.MAX.atTime(23, 59, 59, 999999999).toInstant(UTC)

  def optional[A, B](raw: Option[A])(
      parse: A => Either[Validation, B]
  ): Either[Validation, Option[B]] =
    raw match
      case None        => Right(None)
      case Some(value) => parse(value).map(Some(_))

  def uuid[A](field: String, raw: String)(parse: String => Option[A]): Either[Validation, A] =
    parse(raw).toRight(Validation(field, "Must be a UUID"))

  def instant(field: String, raw: String): Either[Validation, Instant] =
    // Every accepted instant must also have a UTC calendar date for daily statistics.
    Try(Instant.parse(raw)).toOption
      .filter(value => !value.isBefore(earliestUtc) && !value.isAfter(latestUtc))
      .toRight(Validation(field, "Must be an ISO-8601 instant with a valid UTC date"))

  def amount(field: String, raw: String): Either[Validation, BigDecimal] =
    Option
      .when(decimalPattern.matches(raw))(BigDecimal(raw))
      .filter(amount => amount.scale <= 8 && amount.precision - amount.scale <= 10)
      .toRight(
        Validation(
          field,
          "Must be an unsigned decimal with up to 10 integer digits and 8 decimal places"
        )
      )

  def nonNegative(field: String, value: Long): Either[Validation, Long] =
    Either.cond(value >= 0, value, Validation(field, "Must be positive or zero"))

  def version(raw: String): Either[Validation, Long] =
    raw.toLongOption
      .filter(_ >= 1)
      .toRight(Validation("expectedVersion", "Must be an integer of at least 1"))
