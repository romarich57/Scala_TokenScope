package tokenscope.domain.validation

import java.time.{Instant, LocalDate}
import java.time.ZoneOffset.UTC
import scala.util.Try
import tokenscope.domain.error.AppError.Validation

/** Shared parsers for raw request fields. Each failure names the JSON field, so the API can return
  * it in the error details without guessing.
  */
object FieldParsers:
  private val decimalPattern = "[0-9]+(?:\\.[0-9]+)?".r
  // Four-digit years only: every accepted instant then has a UTC calendar date, round-trips through
  // PostgreSQL and is printed back as plain ISO-8601, without the "+" sign used beyond year 9999.
  private val earliestUtc = LocalDate.of(1, 1, 1).atStartOfDay().toInstant(UTC)
  private val latestUtc = LocalDate.of(9999, 12, 31).atTime(23, 59, 59, 999999999).toInstant(UTC)

  def optional[A, B](raw: Option[A])(
      parse: A => Either[Validation, B]
  ): Either[Validation, Option[B]] =
    raw match
      case None        => Right(None)
      case Some(value) => parse(value).map(Some(_))

  def uuid[A](field: String, raw: String)(parse: String => Option[A]): Either[Validation, A] =
    parse(raw).toRight(Validation(field, "Must be a UUID"))

  def instant(field: String, raw: String): Either[Validation, Instant] =
    Try(Instant.parse(raw)).toOption
      .filter(value => !value.isBefore(earliestUtc) && !value.isAfter(latestUtc))
      .toRight(Validation(field, "Must be an ISO-8601 instant between years 0001 and 9999"))

  /** Prices arrive as JSON strings, never as numbers, so no binary floating point is involved. The
    * bounds match the `NUMERIC(18,8)` price columns.
    */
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
