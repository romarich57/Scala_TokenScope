package tokenscope.infrastructure.config

import java.nio.file.Path
import zio.test.*

object AppConfigSpec extends ZIOSpecDefault:
  private val home = Path.of("/fixture-home")
  private def parse(lookup: String => Option[String]) = AppConfig.fromEnv(lookup, home)

  private def env(pairs: (String, String)*): String => Option[String] = pairs.toMap.get

  def spec = suite("AppConfig.fromEnv")(
    test("uses the supplied home, accepts local import overrides and bounds the polling interval") {
      val custom = parse(
        env("CLAUDE_HOME" -> "/example/claude", "CODEX_HOME" -> " ", "IMPORT_INTERVAL" -> "5m")
      )
      assertTrue(
        parse(env()).map(_.imports) == Right(ImportConfig.defaults(home)),
        custom.map(_.imports.claudeHome) == Right(Path.of("/example/claude")),
        custom.map(_.imports.codexHome) == Right(home.resolve(".codex")),
        custom.map(_.imports.interval) == Right(Some(zio.Duration.fromSeconds(300))),
        List("30s", "1m", "1h").forall(interval =>
          parse(env("IMPORT_INTERVAL" -> interval)).isRight
        ),
        List("29s", "0m", "-1h", "5minutes", "9999999999999999999h")
          .forall(interval => parse(env("IMPORT_INTERVAL" -> interval)).isLeft)
      )
    },
    test("binds to loopback by default and allows the container's internal bind explicitly") {
      assertTrue(
        parse(env()).map(_.serverHost) == Right("127.0.0.1"),
        parse(env("SERVER_HOST" -> "0.0.0.0")).map(_.serverHost) == Right("0.0.0.0"),
        parse(env("SERVER_HOST" -> "invalid", "DB_PORT" -> "65536")).left
          .map(_.size) == Left(2)
      )
    },
    test("reads PostgreSQL settings without exposing the configured password in text") {
      val password = " a test-only password "
      val result = parse(
        env(
          "DB_HOST" -> "database",
          "DB_PORT" -> "55432",
          "POSTGRES_DB" -> "example",
          "POSTGRES_USER" -> "tester",
          "POSTGRES_PASSWORD" -> password,
          "DB_POOL_SIZE" -> "50"
        )
      )
      assertTrue(
        result.map(_.postgres) == Right(
          PostgresConfig("database", 55432, "example", "tester", password, 50)
        ),
        !result.toString.contains(password)
      )
    },
    test(
      "accumulates pool and database port validation failures with server configuration failures"
    ) {
      val result =
        parse(env("SERVER_PORT" -> "invalid", "DB_PORT" -> "0", "DB_POOL_SIZE" -> "51"))
      assertTrue(result.left.map(_.size) == Left(3))
    },
    test("uses defaults when nothing is set") {
      assertTrue(
        parse(env()) == Right(AppConfig(8080, StorageMode.Postgres, ImportConfig.defaults(home)))
      )
    },
    test("treats blank values as unset") {
      assertTrue(
        parse(env("SERVER_PORT" -> "  ", "STORAGE" -> "")) ==
          Right(AppConfig(8080, StorageMode.Postgres, ImportConfig.defaults(home)))
      )
    },
    test("reads port and storage, storage being case-insensitive") {
      assertTrue(
        parse(env("SERVER_PORT" -> "9090", "STORAGE" -> "MEMORY")) ==
          Right(AppConfig(9090, StorageMode.Memory, ImportConfig.defaults(home)))
      )
    },
    test("rejects a non-numeric port") {
      assertTrue(parse(env("SERVER_PORT" -> "abc")).isLeft)
    },
    test("rejects an out-of-range port") {
      assertTrue(
        parse(env("SERVER_PORT" -> "0")).isLeft,
        parse(env("SERVER_PORT" -> "65536")).isLeft
      )
    },
    test("reports every invalid value at once") {
      val result = parse(env("SERVER_PORT" -> "abc", "STORAGE" -> "redis"))
      assertTrue(result.left.map(_.size) == Left(2))
    },
    test("parses a CORS allowlist and normalizes default ports") {
      val result = parse(
        env("CORS_ALLOWED_ORIGINS" -> " https://example.com:443, http://127.0.0.1:8081 ")
      )
      assertTrue(
        result.map(_.corsAllowedOrigins) == Right(
          Set("https://example.com", "http://127.0.0.1:8081")
        )
      )
    },
    test("rejects malformed or overly broad origins and accumulates the error") {
      val values = List(
        "*",
        "null",
        "http://localhost:3000/path",
        "http://user@localhost",
        "http://localhost,"
      )
      assertTrue(
        values.forall(value =>
          parse(env("CORS_ALLOWED_ORIGINS" -> value, "SERVER_PORT" -> "invalid")).left
            .map(_.size) == Left(2)
        )
      )
    }
  )
