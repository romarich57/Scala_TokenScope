package tokenscope.infrastructure.config

import zio.test.*

object AppConfigSpec extends ZIOSpecDefault:

  private def env(pairs: (String, String)*): String => Option[String] = pairs.toMap.get

  def spec = suite("AppConfig.fromEnv")(
    test("binds to loopback by default and allows the container's internal bind explicitly") {
      assertTrue(
        AppConfig.fromEnv(env()).map(_.serverHost) == Right("127.0.0.1"),
        AppConfig.fromEnv(env("SERVER_HOST" -> "0.0.0.0")).map(_.serverHost) == Right("0.0.0.0"),
        AppConfig
          .fromEnv(env("SERVER_HOST" -> "invalid", "DB_PORT" -> "65536"))
          .left
          .map(_.size) == Left(2)
      )
    },
    test("reads PostgreSQL settings without exposing the configured password in text") {
      val password = " a test-only password "
      val result = AppConfig.fromEnv(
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
        AppConfig.fromEnv(env("SERVER_PORT" -> "invalid", "DB_PORT" -> "0", "DB_POOL_SIZE" -> "51"))
      assertTrue(result.left.map(_.size) == Left(3))
    },
    test("uses defaults when nothing is set") {
      assertTrue(AppConfig.fromEnv(env()) == Right(AppConfig(8080, StorageMode.Postgres)))
    },
    test("treats blank values as unset") {
      assertTrue(
        AppConfig.fromEnv(env("SERVER_PORT" -> "  ", "STORAGE" -> "")) ==
          Right(AppConfig(8080, StorageMode.Postgres))
      )
    },
    test("reads port and storage, storage being case-insensitive") {
      assertTrue(
        AppConfig.fromEnv(env("SERVER_PORT" -> "9090", "STORAGE" -> "MEMORY")) ==
          Right(AppConfig(9090, StorageMode.Memory))
      )
    },
    test("rejects a non-numeric port") {
      assertTrue(AppConfig.fromEnv(env("SERVER_PORT" -> "abc")).isLeft)
    },
    test("rejects an out-of-range port") {
      assertTrue(
        AppConfig.fromEnv(env("SERVER_PORT" -> "0")).isLeft,
        AppConfig.fromEnv(env("SERVER_PORT" -> "65536")).isLeft
      )
    },
    test("reports every invalid value at once") {
      val result = AppConfig.fromEnv(env("SERVER_PORT" -> "abc", "STORAGE" -> "redis"))
      assertTrue(result.left.map(_.size) == Left(2))
    },
    test("parses a CORS allowlist and normalizes default ports") {
      val result = AppConfig.fromEnv(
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
          AppConfig
            .fromEnv(env("CORS_ALLOWED_ORIGINS" -> value, "SERVER_PORT" -> "invalid"))
            .left
            .map(_.size) == Left(2)
        )
      )
    }
  )
