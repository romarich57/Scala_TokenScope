package tokenscope.api

import zio.http.*
import zio.test.*

object HealthEndpointsSpec extends ZIOSpecDefault:

  def spec = suite("HealthEndpoints")(
    test("GET /health answers 200 with status UP") {
      for
        response <- HealthEndpoints.routes.runZIO(Request.get(URL.root / "health"))
        body <- response.body.asString
      yield assertTrue(
        response.status == Status.Ok,
        body.contains("\"status\":\"UP\"")
      )
    },
    test("unknown paths answer 404") {
      for response <- HealthEndpoints.routes.runZIO(Request.get(URL.root / "nope"))
      yield assertTrue(response.status == Status.NotFound)
    }
  )
