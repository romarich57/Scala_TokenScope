package tokenscope.domain.ingest

import java.time.Instant
import tokenscope.domain.validation.FieldParsers
import zio.json.*

private[ingest] object LogMetadata:
  final case class EventType(`type`: String) derives JsonDecoder

  def decode[A: JsonDecoder](line: String): Either[ParseError, A] =
    // Decoder messages can include input. Keep only a fixed error category.
    line.fromJson[A].left.map(_ => ParseError.InvalidJson)

  def model(raw: String): Either[ParseError, String] =
    Either.cond(
      raw.nonEmpty && raw.codePointCount(0, raw.length) <= 200 &&
        !raw
          .codePoints()
          .anyMatch(c =>
            Character.isWhitespace(c) || Character.isSpaceChar(c) || Character.isISOControl(c)
          ),
      raw,
      ParseError.InvalidMetadata
    )

  def path(raw: String): Either[ParseError, String] =
    Either.cond(
      !raw.isBlank && !raw.exists(Character.isISOControl(_)),
      raw,
      ParseError.InvalidMetadata
    )

  def timestamp(raw: String): Either[ParseError, Instant] =
    FieldParsers.instant("timestamp", raw).left.map(_ => ParseError.InvalidMetadata)

  def required[A](value: Option[A]): Either[ParseError, A] =
    value.toRight(ParseError.InvalidMetadata)
