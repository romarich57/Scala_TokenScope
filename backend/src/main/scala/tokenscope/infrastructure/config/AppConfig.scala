package tokenscope.infrastructure.config

import java.net.URI
import java.nio.file.Path
import java.util.Locale
import scala.util.Try
import zio.*

/** Where consumptions are stored. Chosen once at startup (PRD §8.5): the two implementations are
  * never used together as competing sources of truth.
  */
enum StorageMode:
  case Memory, Postgres

/** Application configuration, read exclusively from environment variables (PRD §15.3). */
final case class AppConfig(
    serverPort: Int,
    storage: StorageMode,
    imports: ImportConfig,
    corsAllowedOrigins: Set[String] = AppConfig.DefaultCorsAllowedOrigins,
    postgres: PostgresConfig = PostgresConfig(),
    serverHost: String = AppConfig.DefaultHost,
    telemetryToken: Option[String] = None
)

object AppConfig:

  val DefaultPort: Int = 8080
  val DefaultHost: String = "127.0.0.1"
  val DefaultStorage: StorageMode = StorageMode.Postgres
  val DefaultCorsAllowedOrigins: Set[String] = Set("http://localhost:3000", "http://localhost:5173")

  /** Pure parsing: takes a lookup function instead of reading the process environment, so that
    * every rule can be unit-tested without touching global state. All errors are accumulated rather
    * than stopping at the first one, so a misconfigured start reports everything at once.
    */
  def fromEnv(lookup: String => Option[String], homeDir: Path): Either[List[String], AppConfig] =
    val port = parsePort(lookup("SERVER_PORT"))
    val storage = parseStorage(lookup("STORAGE"))
    val origins = parseOrigins(lookup("CORS_ALLOWED_ORIGINS"))
    val postgres = PostgresConfig.fromEnv(lookup)
    val host = parseHost(lookup("SERVER_HOST"))
    val imports = ImportConfig.fromEnv(lookup, homeDir)
    (port, storage, origins, postgres, host, imports) match
      case (Right(p), Right(s), Right(o), Right(db), Right(h), Right(i)) =>
        Right(AppConfig(p, s, i, o, db, h, nonBlank(lookup("TELEMETRY_TOKEN"))))
      case _ =>
        Left(
          port.left.toSeq.toList ++ storage.left.toSeq.toList ++ origins.left.toSeq.toList ++
            postgres.left.toSeq.toList.flatten ++ host.left.toSeq.toList ++ imports.left.toSeq.toList.flatten
        )

  private def parseHost(raw: Option[String]): Either[String, String] =
    nonBlank(raw).getOrElse(DefaultHost) match
      case value @ ("127.0.0.1" | "0.0.0.0") => Right(value)
      case _                                 => Left("SERVER_HOST must be '127.0.0.1' or '0.0.0.0'")

  private def parsePort(raw: Option[String]): Either[String, Int] =
    nonBlank(raw) match
      case None        => Right(DefaultPort)
      case Some(value) =>
        value.toIntOption
          .filter(p => p >= 1 && p <= 65535)
          .toRight(s"SERVER_PORT must be an integer between 1 and 65535, got '$value'")

  private def parseStorage(raw: Option[String]): Either[String, StorageMode] =
    nonBlank(raw).map(_.toLowerCase) match
      case None             => Right(DefaultStorage)
      case Some("memory")   => Right(StorageMode.Memory)
      case Some("postgres") => Right(StorageMode.Postgres)
      case Some(other)      => Left(s"STORAGE must be 'memory' or 'postgres', got '$other'")

  private def nonBlank(raw: Option[String]): Option[String] = raw.map(_.trim).filter(_.nonEmpty)

  private def parseOrigins(raw: Option[String]): Either[String, Set[String]] =
    nonBlank(raw).fold[Either[String, Set[String]]](Right(DefaultCorsAllowedOrigins)) { value =>
      val entries = value.split(",", -1).toList.map(_.trim)
      val origins = entries.flatMap(parseOrigin)
      Either.cond(
        origins.size == entries.size,
        origins.toSet,
        "CORS_ALLOWED_ORIGINS must contain comma-separated HTTP(S) origins without paths or credentials"
      )
    }

  private def parseOrigin(raw: String): Option[String] =
    for
      uri <- Try(URI(raw)).toOption
      scheme <- Option(uri.getScheme)
        .map(_.toLowerCase(Locale.ROOT))
        .filter(s => s == "http" || s == "https")
      host <- Option(uri.getHost).map(_.toLowerCase(Locale.ROOT))
      port = uri.getPort
      if (port == -1 || (port >= 1 && port <= 65535)) &&
        Option(uri.getRawPath).forall(_.isEmpty) && Option(uri.getRawUserInfo).isEmpty &&
        Option(uri.getRawQuery).isEmpty && Option(uri.getRawFragment).isEmpty
    yield
      val defaultPort = (scheme == "http" && port == 80) || (scheme == "https" && port == 443)
      if port == -1 || defaultPort then s"$scheme://$host" else s"$scheme://$host:$port"

  /** Reads the real environment through ZIO's `System` service and fails at startup on invalid
    * values, instead of silently falling back to defaults.
    */
  val layer: ZLayer[Any, IllegalArgumentException, AppConfig] =
    ZLayer.fromZIO {
      for
        env <- System.envs.orDie
        home <- System
          .property("user.home")
          .orDie
          .someOrFail(IllegalArgumentException("User home directory is unavailable"))
        config <- ZIO
          .fromEither(fromEnv(env.get, Path.of(home)))
          .mapError(errors =>
            IllegalArgumentException(errors.mkString("Invalid configuration: ", "; ", ""))
          )
      yield config
    }
