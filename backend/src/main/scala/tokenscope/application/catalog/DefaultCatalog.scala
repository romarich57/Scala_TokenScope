package tokenscope.application.catalog

import java.time.Instant
import tokenscope.domain.model.*

/** The catalogue inserted at startup. Identifiers are UUID v5, so every installation and every
  * restart produces the same IDs. Only Anthropic models have prices: the other providers start
  * without models rather than with invented prices.
  */
object DefaultCatalog:
  def providerId(slug: String): ProviderId = ProviderId(DeterministicUuid.from(s"provider:$slug"))

  def modelId(providerSlug: String, identifier: String): ModelId =
    ModelId(DeterministicUuid.from(s"model:$providerSlug/$identifier"))

  def providers(now: Instant): List[Provider] =
    List(
      "anthropic" -> "Anthropic",
      "openai" -> "OpenAI",
      "google" -> "Google",
      "mistral" -> "Mistral AI",
      "deepseek" -> "DeepSeek",
      "local" -> "Local models"
    ).map((slug, name) => Provider(providerId(slug), name, slug, now))

  def models(now: Instant): List[Model] =
    // Anthropic pricing, snapshot specified for November 3, 2026:
    // https://platform.claude.com/docs/en/about-claude/pricing
    // Claude Code uses the one-hour write price (2x base input), rather than the five-minute rate.
    // Fable 5.2, Opus 5.5 and Sonnet 5.5 have explicit cache read prices; the other reads
    // follow the standard 0.1x input rule. Haiku 5.5 prices apply up to 100,000 prompt tokens.
    List(
      ("claude-fable-5-2", "Claude Fable 5.2", "8", "40", "0.20", "16"),
      ("claude-opus-5-5", "Claude Opus 5.5", "4", "20", "0.20", "8"),
      ("claude-opus-5", "Claude Opus 5", "5", "25", "0.50", "10"),
      ("claude-opus-4-8", "Claude Opus 4.8", "5", "25", "0.50", "10"),
      ("claude-sonnet-5-5", "Claude Sonnet 5.5", "2", "10", "0.10", "4"),
      ("claude-sonnet-5", "Claude Sonnet 5", "2", "10", "0.20", "4"),
      ("claude-haiku-5-5", "Claude Haiku 5.5", "0.10", "0.50", "0.01", "0.20")
    ).map { (identifier, name, input, output, read, write) =>
      val pricing = ModelPricing(
        BigDecimal(input),
        BigDecimal(output),
        Some(BigDecimal(read)),
        Some(BigDecimal(write))
      )
      Model(
        modelId("anthropic", identifier),
        providerId("anthropic"),
        name,
        identifier,
        Some(pricing),
        now,
        now
      )
    }
