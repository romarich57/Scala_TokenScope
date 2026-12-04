package tokenscope.infrastructure.config

import zio.*

/** Where consumptions are stored. Chosen once at startup (PRD §8.5): the two implementations are
  * never used together as competing sources of truth.
  */
enum StorageMode:
  case Memory, Postgres

/** Application configuration, read exclusively from environment variables (PRD §15.3). */
final case class AppConfig(serverPort: Int, storage: StorageMode)

object AppConfig:

  val DefaultPort: Int = 8080
  val DefaultStorage: StorageMode = StorageMode.Postgres

  /** Pure parsing: takes a lookup function instead of reading the process environment, so that
    * every rule can be unit-tested without touching global state. All errors are accumulated rather
    * than stopping at the first one, so a misconfigured start reports everything at once.
    */
  def fromEnv(lookup: String => Option[String]): Either[List[String], AppConfig] =
    val port = parsePort(lookup("SERVER_PORT"))
    val storage = parseStorage(lookup("STORAGE"))
    (port, storage) match
      case (Right(p), Right(s)) => Right(AppConfig(p, s))
      case _                    => Left(port.left.toSeq.toList ++ storage.left.toSeq.toList)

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

  /** Reads the real environment through ZIO's `System` service and fails at startup on invalid
    * values, instead of silently falling back to defaults.
    */
  val layer: ZLayer[Any, IllegalArgumentException, AppConfig] =
    ZLayer.fromZIO {
      for
        env <- System.envs.orDie
        config <- ZIO
          .fromEither(fromEnv(env.get))
          .mapError(errors =>
            IllegalArgumentException(errors.mkString("Invalid configuration: ", "; ", ""))
          )
      yield config
    }
