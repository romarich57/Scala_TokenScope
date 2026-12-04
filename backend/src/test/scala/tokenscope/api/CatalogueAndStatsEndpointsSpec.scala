package tokenscope.api

import java.time.Instant
import tokenscope.AppLayers
import tokenscope.application.catalog.DefaultCatalog
import tokenscope.application.service.StatsService
import zio.http.*
import zio.json.ast.Json
import zio.test.*
import ApiTestSupport.*

object CatalogueAndStatsEndpointsSpec extends ZIOSpecDefault:
  def spec = suite("Catalogue, demo and statistics HTTP endpoints")(
    test("reads providers and models, creates a model and patches or clears prices") {
      val provider = DefaultCatalog.providerId("openai").value.toString
      val path = s"$prefix/models"
      seed {
        for
          providers <- call(s"$prefix/providers")
          created <- call(
            path,
            Method.POST,
            s"""{"providerId":"$provider","name":"API Model","modelIdentifier":"api-model"}"""
          )
          id = created.text("id").getOrElse("missing")
          models <- call(s"$path?providerId=$provider")
          patched <- call(
            s"$path/$id/pricing",
            Method.PATCH,
            """{"pricing":{"inputPricePerMillion":"2.00","outputPricePerMillion":"4.000","cacheReadPricePerMillion":"0.2"}}"""
          )
          missing <- call(s"$path/$id/pricing", Method.PATCH, "{}")
          cleared <- call(s"$path/$id/pricing", Method.PATCH, """{"pricing":null}""")
          invalid <- call(
            s"$path/$id/pricing",
            Method.PATCH,
            """{"pricing":{"inputPricePerMillion":"-1"}}"""
          )
          unknown <- call(s"$path?providerId=unknown")
          dup <- call(
            path,
            Method.POST,
            s"""{"providerId":"$provider","name":"Another","modelIdentifier":"api-model"}"""
          )
          badOwner <- call(
            path,
            Method.POST,
            """{"providerId":"00000000-0000-0000-0000-000000000000","name":"Unknown","modelIdentifier":"api-model"}"""
          )
        yield assertTrue(
          providers.status == Status.Ok,
          providers.json().exists { case Json.Arr(items) => items.size == 6; case _ => false },
          created.status == Status.Created,
          created.text("providerSlug").contains("openai"),
          created.json("pricing").contains(Json.Null),
          models.status == Status.Ok,
          models.body.contains("api-model"),
          patched.status == Status.Ok,
          patched.text("pricing", "inputPricePerMillion").contains("2"),
          patched.text("pricing", "cacheReadPricePerMillion").contains("0.2"),
          missing.status == Status.BadRequest,
          missing.error("VALIDATION_ERROR"),
          cleared.status == Status.Ok,
          cleared.json("pricing").contains(Json.Null),
          invalid.status == Status.BadRequest,
          invalid.error("VALIDATION_ERROR", Some("inputPricePerMillion")),
          unknown.status == Status.BadRequest,
          unknown.error("VALIDATION_ERROR", Some("providerId")),
          dup.status == Status.Conflict,
          dup.error("DUPLICATE_MODEL"),
          badOwner.status == Status.NotFound,
          badOwner.error("PROVIDER_NOT_FOUND")
        )
      }
    },
    test("lists projects and rejects an invalid or duplicate project") {
      seed {
        for
          created <- call(s"$prefix/projects", Method.POST, """{"name":" Équipe IA "}""")
          read <- call(s"$prefix/projects")
          invalid <- call(s"$prefix/projects", Method.POST, """{"name":""}""")
          dup <- call(s"$prefix/projects", Method.POST, """{"name":"Equipe IA"}""")
        yield assertTrue(
          created.status == Status.Created,
          created.text("slug").contains("equipe-ia"),
          created.json("localPath").contains(Json.Null),
          read.status == Status.Ok,
          read.body.contains("equipe-ia"),
          invalid.status == Status.BadRequest,
          invalid.error("VALIDATION_ERROR", Some("name")),
          dup.status == Status.Conflict,
          dup.error("DUPLICATE_PROJECT")
        )
      }
    },
    test("loads demo explicitly and consistently filters statistics, top, projects and CSV") {
      seed {
        for
          _ <- TestClock.setTime(Instant.parse("2026-12-04T11:00:00Z"))
          _ <- project("Empty project")
          empty <- call(s"$prefix/stats")
          load <- call(s"$prefix/demo/load", Method.POST)
          again <- call(s"$prefix/demo/load", Method.POST)
          stats <- call(s"$prefix/stats?source=DEMO")
          top <- call(s"$prefix/stats/top?metric=totalCost&n=3&source=DEMO")
          projects <- call(s"$prefix/stats/projects?source=DEMO")
          csv <- call(s"$prefix/requests/export/csv?source=DEMO")
          invalidStats <- call(s"$prefix/stats?source=unknown")
          invalidTop <- call(s"$prefix/stats/top?metric=totalCost&n=0")
          invalidProjects <- call(s"$prefix/stats/projects?from=no")
          invalidCsv <- call(s"$prefix/requests/export/csv?status=no")
        yield assertTrue(
          empty.status == Status.Ok,
          empty.json("summary", "requestCount").contains(Json.Num(0)),
          empty.json("summary", "successRatePercent").contains(Json.Null),
          empty.body.contains("\"daily\":[]"),
          load.status == Status.Ok,
          load.json("requestsInserted").contains(Json.Num(480)),
          again.status == Status.Ok,
          again.json("requestsSkipped").contains(Json.Num(480)),
          stats.status == Status.Ok,
          stats.json("summary", "requestCount").contains(Json.Num(480)),
          top.status == Status.Ok,
          top.json("entries").exists { case Json.Arr(items) => items.size == 3; case _ => false },
          projects.status == Status.Ok,
          projects.body.contains("Empty project"),
          csv.status == Status.Ok,
          csv.headers.get("content-type").exists(_.toLowerCase == "text/csv; charset=utf-8"),
          csv.headers
            .get("content-disposition")
            .contains("attachment; filename=\"tokenscope-requests-2026-12-04.csv\""),
          csv.body.startsWith("id,occurred_at,project,provider,model,source,"),
          csv.body.linesIterator.size == 481,
          invalidStats.status == Status.BadRequest,
          invalidStats.error("VALIDATION_ERROR", Some("source")),
          invalidTop.status == Status.BadRequest,
          invalidTop.error("VALIDATION_ERROR", Some("n")),
          invalidProjects.status == Status.BadRequest,
          invalidProjects.error("VALIDATION_ERROR", Some("from")),
          invalidCsv.status == Status.BadRequest,
          invalidCsv.error("VALIDATION_ERROR", Some("status"))
        )
      }
    },
    test("returns 422 for a bounded analytics operation rather than reporting partial results") {
      val limited = AppLayers.memory >+> StatsService.withLimit(1)
      (for
        _ <- tokenscope.application.catalog.CatalogSeeder.seed
        _ <- call(s"$prefix/demo/load", Method.POST)
        reply <- call(s"$prefix/stats")
      yield assertTrue(
        reply.status == Status.UnprocessableEntity,
        reply.error("ANALYTICS_LIMIT_EXCEEDED"),
        reply.text("error", "details", "limit").contains("1")
      )).provideSomeLayer[zio.Scope](limited)
    },
    test("reports missing catalogue if demo loading is attempted before seeding") {
      call(s"$prefix/demo/load", Method.POST)
        .map(reply =>
          assertTrue(reply.status == Status.NotFound, reply.error("PROVIDER_NOT_FOUND"))
        )
        .provideSomeLayer[zio.Scope](AppLayers.memory)
    }
  )
