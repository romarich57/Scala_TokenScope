package tokenscope.domain.model

import java.util.UUID
import tokenscope.domain.RequestViewFixtures.*
import zio.test.*

object RequestModelSpec extends ZIOSpecDefault:
  def spec = suite("Request model")(
    test("parses all UUID categories and rejects malformed, abbreviated or padded input") {
      val raw = "153A3D6C-5F2A-4F8E-971B-8C586312F97E"
      val uuid = UUID.fromString(raw)
      assertTrue(
        ProjectId.fromString(raw).map(_.value).contains(uuid),
        ProviderId.fromString(raw).map(_.value).contains(uuid),
        ModelId.fromString(raw).map(_.value).contains(uuid),
        RequestId.fromString(raw).map(_.value).contains(uuid),
        ProjectId.fromString("1-1-1-1-1").isEmpty,
        ProviderId.fromString("").isEmpty,
        ModelId.fromString("g" + raw.drop(1)).isEmpty,
        RequestId.fromString(" " + raw).isEmpty
      )
    },
    test("round-trips the documented enum values and rejects unknown spelling and case") {
      assertTrue(
        RequestStatus.values.forall(v => RequestStatus.fromWire(v.wire).contains(v)),
        RequestSource.values.forall(v => RequestSource.fromWire(v.wire).contains(v)),
        SortField.values.forall(v => SortField.fromWire(v.wire).contains(v)),
        SortOrder.values.forall(v => SortOrder.fromWire(v.wire).contains(v)),
        RankingMetric.values.forall(v => RankingMetric.fromWire(v.wire).contains(v)),
        RequestStatus.fromWire("success").isEmpty,
        RequestSource.fromWire("CLAUDE-CODE").isEmpty,
        SortField.fromWire("total_tokens").isEmpty,
        SortOrder.fromWire("ASC").isEmpty,
        RankingMetric.fromWire("").isEmpty
      )
    },
    test("uses a stable UUID v5 with the standard variant and hashes UTF-8 bytes") {
      val key = "model:anthropic/é"
      val id = DeterministicUuid.from(key)
      assertTrue(
        id.toString == "7dad4b2a-286a-58d6-b76d-d7aaf579190f",
        id == DeterministicUuid.from(key),
        id != DeterministicUuid.from(key + "x"),
        id.version() == 5,
        id.variant() == 2
      )
    },
    test("matches all supplied filters with an inclusive start and exclusive end") {
      val start = view("start")
      val filters = RequestFilters(
        Some(projectId),
        Some(providerId),
        Some(modelId),
        Some(RequestStatus.Success),
        Some(RequestSource.External),
        Some(date),
        Some(date.plusSeconds(60))
      )
      assertTrue(
        filters.matches(start),
        filters.matches(view("inside", at = date.plusSeconds(60).minusNanos(1))),
        !filters.matches(view("before", at = date.minusNanos(1))),
        !filters.matches(view("end", at = date.plusSeconds(60))),
        !filters.matches(view("failed", status = RequestStatus.Error)),
        !filters.copy(projectId = Some(ProjectId(DeterministicUuid.from("other")))).matches(start),
        !filters.copy(modelId = Some(ModelId(DeterministicUuid.from("other")))).matches(start),
        !filters
          .copy(providerId = Some(ProviderId(DeterministicUuid.from("other"))))
          .matches(start),
        !filters.copy(source = Some(RequestSource.Demo)).matches(start)
      )
    },
    test("sorts known values in either direction, always placing unknown values last") {
      val low = view("low", Some(TokenUsage(0, 0, 0, 0)), Some(BigDecimal("0")), Some(0L))
      val high = view("high", Some(TokenUsage(0, 1, 2, 3)), Some(BigDecimal("0.12")), Some(15L))
      val unknown = view("unknown")
      val unordered = List(unknown, high, low)
      val sorts = List(SortField.Cost, SortField.Latency, SortField.TotalTokens)
      assertTrue(
        sorts.forall(sort =>
          Paging.sortViews(unordered, sort, SortOrder.Asc) == List(low, high, unknown)
        ),
        sorts.forall(sort =>
          Paging.sortViews(unordered, sort, SortOrder.Desc) == List(high, low, unknown)
        ),
        high.request.usage.map(_.total).contains(6L)
      )
    },
    test("breaks ties by ascending UUID even when the primary key is descending") {
      val first = view("first")
      val last = view("last")
      val low = first.copy(request =
        first.request.copy(id = RequestId(UUID.fromString("00000000-0000-0000-0000-000000000001")))
      )
      val high = last.copy(request =
        last.request.copy(id = RequestId(UUID.fromString("f0000000-0000-0000-0000-000000000002")))
      )
      val later = view("later", at = date.plusSeconds(1))
      assertTrue(
        Paging.sortViews(List(high, later, low), SortField.OccurredAt, SortOrder.Desc) == List(
          later,
          low,
          high
        ),
        Paging.sortViews(List(high, low), SortField.Cost, SortOrder.Desc) == List(low, high)
      )
    },
    test("computes pagination using the full total and avoids overflow while rounding up") {
      assertTrue(
        PageRequest(1, 20, SortField.Latency, SortOrder.Asc).offset == 0L,
        PageRequest(Int.MaxValue, 100, SortField.Latency, SortOrder.Asc).offset == 214748364600L,
        Page(Nil, 0L).totalPages(20) == 0L,
        Page(Nil, 40L).totalPages(20) == 2L,
        Page(Nil, 41L).totalPages(20) == 3L,
        Page(Nil, Long.MaxValue).totalPages(2) == 4611686018427387904L
      )
    }
  )
