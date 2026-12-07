package tokenscope.api

import java.nio.charset.StandardCharsets.UTF_8
import tokenscope.api.csv.CsvExporter
import tokenscope.application.service.StatsService
import tokenscope.domain.model.UserId
import zio.ZIO
import zio.http.*
import zio.http.codec.Doc
import zio.http.endpoint.Endpoint

/** CSV export of every consumption matching the filters, bounded like the statistics (422 above the
  * analytics limit).
  */
object CsvEndpoints:
  private val csv = MediaType.text.csv
  private given zio.http.codec.HttpContentCodec[String] = ApiWire.rawText(csv)
  private val filenameHeader = "Content-Disposition"

  private[api] val exportCsv = ApiErrors.endpoint(
    Endpoint(RoutePattern.GET / ApiWire.prefix / "requests" / "export" / "csv")
      .query[FilterQuery]
      .out[String](csv)
      .outHeader[String](filenameHeader)
      ?? Doc.p("Download all matching consumptions as a UTF-8 CSV file."),
    Status.BadRequest,
    Status.Unauthorized,
    Status.UnprocessableEntity
  )

  val routes: Routes[StatsService & UserId, Nothing] = Routes(exportCsv.implement { raw =>
    ApiErrors.map {
      for
        userId  <- ZIO.service[UserId]
        filters <- ZIO.fromEither(raw.validated)
        service <- ZIO.service[StatsService]
        rows    <- service.exportRows(userId, filters)
        date    <- service.exportDate
      yield (CsvExporter.render(rows), s"""attachment; filename="tokenscope-requests-$date.csv"""")
    }
    // Declare UTF-8 explicitly so spreadsheets read accented names correctly.
  }).transform(handler =>
    handler.map { response =>
      if response.status == Status.Ok then
        response.updateHeaders(headers =>
          headers.modify {
            case _: Header.ContentType => Header.ContentType(csv, charset = Some(UTF_8))
            case header                => header
          }
        )
      else response
    }
  )