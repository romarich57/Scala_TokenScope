package tokenscope.domain.analytics

import java.util.UUID
import tokenscope.domain.RequestViewFixtures.*
import tokenscope.domain.model.*
import zio.test.*

object RankingsSpec extends ZIOSpecDefault:
  private val localProvider = ProviderId(DeterministicUuid.from("provider:local"))
  private val secondProject = ProjectId(DeterministicUuid.from("project:second"))

  private def forModel(row: RequestView, identifier: String, id: ModelId): RequestView =
    row.copy(
      request = row.request.copy(modelId = id),
      modelIdentifier = identifier,
      modelName = identifier
    )

  private def model(identifier: String): ModelId = ModelId(
    DeterministicUuid.from("test:" + identifier)
  )

  def spec = suite("Rankings and breakdowns")(
    test("groups the same snapshot by provider, model and project") {
      val first = view("first", Some(TokenUsage(2, 1, 0, 0)), Some(BigDecimal("0.12")), Some(80))
      val second = forModel(
        view("second", Some(TokenUsage(20, 1, 0, 0)), Some(BigDecimal("0.01"))),
        "local-test",
        model("local-test")
      ).copy(providerId = localProvider, providerSlug = "local", providerName = "Local")
      val third = view("third", latency = Some(120))
      val otherProject =
        third.copy(request = third.request.copy(projectId = secondProject), projectName = "Other")
      val rows = List(second, otherProject, first)
      val firstProvider = Breakdown(
        ProviderKey(providerId, "anthropic"),
        "Anthropic",
        GroupMetrics(2, 3, BigDecimal("0.12"), Some(BigDecimal("100.00")))
      )
      assertTrue(
        Breakdowns.byProvider(rows).headOption.contains(firstProvider),
        Breakdowns.byProvider(rows).map(_.key.id) == List(providerId, localProvider),
        Breakdowns.byModel(rows).map(_.key.identifier) == List("test-model", "local-test"),
        Breakdowns.byProject(rows).map(group => (group.name, group.metrics.requestCount)) ==
          List(("Project", 2L), ("Other", 1L)),
        Breakdowns.byProject(rows).flatMap(_.metrics.averageLatencyMs) ==
          List(BigDecimal("80.00"), BigDecimal("120.00"))
      )
    },
    test("breaks equal breakdown costs by total tokens and then name") {
      val rows = List(
        ("Bravo", 3L),
        ("Zulu", 4L),
        ("Alpha", 3L)
      ).map { (name, count) =>
        forModel(view(name, Some(TokenUsage(count, 0, 0, 0))), name, model(name))
      }
      assertTrue(Breakdowns.byModel(rows).map(_.name) == List("Zulu", "Alpha", "Bravo"))
    },
    test("uses eligible samples for each metric, including known zeros, and honors N") {
      val a = view("a", Some(TokenUsage(1, 4, 0, 4)), Some(BigDecimal("0.1")), Some(20L))
      val unknown = view("unknown")
      val b = forModel(
        view("b", Some(TokenUsage(0, 0, 0, 0)), Some(BigDecimal(0L)), Some(0L)),
        "b",
        model("b")
      )
      val c = forModel(view("c", Some(TokenUsage(11, 0, 0, 0))), "c", model("c"))
      val d = forModel(view("d"), "d", model("d"))
      val rows = List(a, unknown, b, c, d)
      val byTokens = TopN.rank(rows, RankingMetric.TotalTokens, 2)
      val byCost = TopN.rank(rows, RankingMetric.TotalCost, 100)
      val byCount = TopN.rank(rows, RankingMetric.RequestCount, 1)
      val byLatency = TopN.rank(rows, RankingMetric.AverageLatency, 100)
      assertTrue(
        byTokens.map(entry => (entry.rank, entry.model.identifier, entry.value)) ==
          List((1, "c", BigDecimal(11L)), (2, "test-model", BigDecimal(9L))),
        byCost.map(entry => (entry.model.identifier, entry.value, entry.requestCount)) ==
          List(("test-model", BigDecimal("0.1"), 1L), ("b", BigDecimal(0L), 1L)),
        byCount.map(entry => (entry.model.identifier, entry.value, entry.requestCount)) ==
          List(("test-model", BigDecimal(2L), 2L)),
        byLatency.map(entry => (entry.model.identifier, entry.value, entry.requestCount)) ==
          List(("b", BigDecimal(0L), 1L), ("test-model", BigDecimal(20L), 1L))
      )
    },
    test("breaks exact metric ties by identifier and then UUID") {
      val low = ModelId(UUID.fromString("00000000-0000-0000-0000-000000000001"))
      val high = ModelId(UUID.fromString("f0000000-0000-0000-0000-000000000002"))
      val z = model("z")
      val rows = List(
        forModel(view("high", latency = Some(250)), "same", high),
        forModel(view("z", latency = Some(250)), "z", z),
        forModel(view("low", latency = Some(250)), "same", low)
      )
      assertTrue(
        TopN.rank(rows, RankingMetric.AverageLatency, 3).map(_.model.id) == List(low, high, z)
      )
    },
    test("compares actual latencies even if two averages display the same rounded number") {
      val fast = model("z-fast")
      val slow = model("a-slow")
      val rows = List
        .tabulate(200) { n =>
          List(
            forModel(view(s"fast-$n", latency = Some(if n == 0 then 2L else 1L)), "z-fast", fast),
            forModel(view(s"slow-$n", latency = Some(if n == 0 then 3L else 1L)), "a-slow", slow)
          )
        }
        .flatten
      val ranked = TopN.rank(rows, RankingMetric.AverageLatency, 2)
      assertTrue(
        ranked.map(_.model.id) == List(fast, slow),
        ranked.map(_.value) == List.fill(2)(BigDecimal("1.01"))
      )
    },
    test("project stats retain empty projects and report the last matching request") {
      val project = Project(projectId, userId, "Usage", "usage", None, None, date)
      val emptyB = Project(secondProject, userId, "Bravo", "bravo", None, None, date)
      val emptyA = Project(
        ProjectId(DeterministicUuid.from("project:alpha")),
        userId,
        "Alpha",
        "alpha",
        None,
        None,
        date
      )
      val later = date.plusSeconds(5)
      val rows = List(
        view("most-recent", at = later),
        view("earlier", Some(TokenUsage(2, 1, 0, 0)), Some(BigDecimal("0.1")))
      )
      assertTrue(
        ProjectStats.compute(List(emptyB, project, emptyA), rows) == List(
          ProjectStatsRow(project, 2, 3, BigDecimal("0.1"), Some(later)),
          ProjectStatsRow(emptyA, 0, 0, BigDecimal(0L), None),
          ProjectStatsRow(emptyB, 0, 0, BigDecimal(0L), None)
        )
      )
    },
    test("no input gives no groups, rankings or project stats") {
      assertTrue(
        Breakdowns.byProvider(Nil).isEmpty,
        Breakdowns.byModel(Nil).isEmpty,
        Breakdowns.byProject(Nil).isEmpty,
        RankingMetric.values.forall(metric => TopN.rank(Nil, metric, 100).isEmpty),
        ProjectStats.compute(Nil, Nil).isEmpty
      )
    }
  )
