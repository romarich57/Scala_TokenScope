package tokenscope.domain.ingest

import tokenscope.domain.model.TokenUsage

object TokenNormalizer:
  def anthropic(
      input: Long,
      output: Long,
      read: Long,
      write: Long
  ): Either[ParseError, TokenUsage] =
    validate(input, output, read, write)

  def openAI(input: Long, output: Long, cached: Long, write: Long): Either[ParseError, TokenUsage] =
    if input < 0 || cached < 0 then Left(ParseError.InvalidTokens)
    // OpenAI already counts reasoning in output and cached reads in input.
    else validate((input - cached).max(0), output, cached, write)

  private def validate(
      input: Long,
      output: Long,
      read: Long,
      write: Long
  ): Either[ParseError, TokenUsage] =
    val counters = List(input, output, read, write)
    Either.cond(
      counters.forall(_ >= 0) && counters.iterator.map(BigInt(_)).sum <= BigInt(Long.MaxValue),
      TokenUsage(input, output, read, write),
      ParseError.InvalidTokens
    )
