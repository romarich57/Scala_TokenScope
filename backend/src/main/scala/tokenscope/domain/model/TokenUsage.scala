package tokenscope.domain.model

/** The four counters are disjoint. Input excludes cache and output includes reasoning. */
final case class TokenUsage(
    inputTokens: Long,
    outputTokens: Long,
    cacheReadTokens: Long,
    cacheWriteTokens: Long
):
  // Cannot overflow: validation rejects counters whose sum exceeds Long.MaxValue.
  def total: Long = inputTokens + outputTokens + cacheReadTokens + cacheWriteTokens
