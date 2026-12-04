package tokenscope.application.demo

import java.time.{Instant, LocalDate}
import java.time.ZoneOffset.UTC
import tokenscope.application.catalog.DefaultCatalog
import tokenscope.domain.model.*
import tokenscope.domain.pricing.CostCalculator

final case class DemoData(projects: List[Project], models: List[Model], requests: List[AIRequest])

object DemoDataset:
  private val days = 30
  private val requestsPerDayAndProject = 4
  private val seed = 8073143L

  def generate(today: LocalDate): DemoData =
    val oldest = today.minusDays(days - 1).atStartOfDay().toInstant(UTC)
    val projects = List(
      "demo-chatbot" -> "Demo Chatbot",
      "demo-rag-assistant" -> "Demo RAG Assistant",
      "demo-content-generator" -> "Demo Content Generator",
      "demo-agents" -> "Demo Agents"
    ).map { (slug, name) =>
      Project(ProjectId(DeterministicUuid.from(s"project:$slug")), name, slug, None, None, oldest)
    }
    val models = demoModels(oldest)
    val allModels = (DefaultCatalog.models(oldest) ++ models).toVector
    val slots = for
      offset <- (0 until days).toList
      project <- projects
      index <- 0 until requestsPerDayAndProject
    yield (offset, project, index)
    val (_, requests) = slots.foldLeft((seed, List.empty[AIRequest])) {
      case ((state, rows), (offset, project, index)) =>
        val choice = next(state)
        val usageSample = next(choice)
        val statusSample = next(usageSample)
        val counts = next(statusSample)
        val selected = allModels((choice % allModels.size).toInt)
        val usage = Option.when(usageSample % 100 >= 5)(tokens(selected, counts))
        val status = if statusSample % 100 < 8 then RequestStatus.Error else RequestStatus.Success
        val at =
          today.minusDays(offset.toLong).atStartOfDay().toInstant(UTC).plusSeconds(counts % 86400)
        // The relative slot is stable even if the demo is reloaded on a different UTC date.
        val id = RequestId(DeterministicUuid.from(s"demo:${project.slug}:$offset:$index"))
        val row = AIRequest(
          id,
          project.id,
          selected.id,
          usage,
          selected.pricing,
          CostCalculator.computeCost(usage, selected.pricing),
          Some(60 + usageSample % 7500),
          status,
          RequestSource.Demo,
          at,
          at,
          at,
          1
        )
        (counts, row :: rows)
    }
    DemoData(projects, models, requests.reverse)

  private def demoModels(now: Instant): List[Model] =
    // The Gemini example has fictitious rates; these models are only created by the demo.
    val gemini = ModelPricing(BigDecimal("1"), BigDecimal("4"), None, None)
    val free = ModelPricing(BigDecimal(0L), BigDecimal(0L), None, None)
    List(
      ("openai", "demo-gpt-model", "Demo GPT", None),
      ("google", "demo-gemini-model", "Demo Gemini", Some(gemini)),
      ("local", "demo-local-llama", "Demo Local Llama", Some(free))
    ).map { (slug, identifier, label, rates) =>
      Model(
        DefaultCatalog.modelId(slug, identifier),
        DefaultCatalog.providerId(slug),
        label,
        identifier,
        rates,
        now,
        now
      )
    }

  private def tokens(model: Model, sample: Long): TokenUsage =
    val cached = model.providerId == DefaultCatalog.providerId("anthropic")
    TokenUsage(
      100 + sample % 4000,
      20 + next(sample) % 1200,
      if cached then 20 + next(next(sample)) % 12000 else 0L,
      if cached then sample % 600 else 0L
    )

  // Park–Miller's recurrence has a fixed seed and fits in a Long before the modulus.
  private def next(state: Long): Long = state * 48271L % 2147483647L
