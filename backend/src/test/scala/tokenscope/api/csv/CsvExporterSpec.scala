package tokenscope.api.csv

import tokenscope.application.repository.RepositoryFixtures.*
import tokenscope.domain.model.{RequestSource, RequestView}
import zio.test.*

object CsvExporterSpec extends ZIOSpecDefault:
  private def row(project: String, providerSlug: String, model: String): RequestView =
    RequestView(
      request(s"$project:$providerSlug:$model").copy(usage = None, source = RequestSource.Demo),
      project,
      provider.id,
      providerSlug,
      "Unused provider name",
      model,
      "Unused model name"
    )

  def spec = suite("CsvExporter")(
    test("writes the exact header and CRLF, and leaves unknown columns empty") {
      val csv = CsvExporter.render(List(row("Test", "openai", "model")))
      val header =
        "id,occurred_at,project,provider,model,source,input_tokens,output_tokens,cache_read_tokens,cache_write_tokens,total_tokens,input_price_per_million_usd,output_price_per_million_usd,cache_read_price_per_million_usd,cache_write_price_per_million_usd,cost_usd,latency_ms,status"
      val lines = csv.split("\r\n").toList
      assertTrue(
        lines.headOption.contains(header),
        lines.size == 2,
        csv.endsWith("\r\n"),
        lines.lift(1).exists(_.endsWith(",Test,openai,model,DEMO,,,,,,,,,,,,SUCCESS")),
        CsvExporter.render(Nil) == header + "\r\n"
      )
    },
    test("escapes quotes and newlines after protecting every spreadsheet formula prefix") {
      val csv = CsvExporter.render(
        List(
          row("=1+1", "+model", "-model"),
          row("@value", "\tdata", "\rdata"),
          row("Commas, quotes \"and\"\nlines", "local", "safe")
        )
      )
      assertTrue(
        csv.contains(",'=1+1,'+model,'-model,"),
        csv.contains(",'@value,'\tdata,\"'\rdata\","),
        csv.contains(",\"Commas, quotes \"\"and\"\"\nlines\",local,safe,")
      )
    }
  )
