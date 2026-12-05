package tokenscope.infrastructure.config

/** Connection settings. The defaults match `docker-compose.yml` and are meant for local use only.
  */
final case class PostgresConfig(
    host: String = "localhost",
    port: Int = 5432,
    database: String = "tokenscope",
    user: String = "tokenscope",
    password: String = "tokenscope_local",
    poolSize: Int = 10
):
  // The password is left out so that logging the configuration can never reveal it.
  override def toString: String =
    s"PostgresConfig(host=$host, port=$port, database=$database, user=$user, poolSize=$poolSize)"

object PostgresConfig:
  def fromEnv(lookup: String => Option[String]): Either[List[String], PostgresConfig] =
    val defaults = PostgresConfig()
    val port = boundedInt(lookup, "DB_PORT", defaults.port, 65535)
    val pool = boundedInt(lookup, "DB_POOL_SIZE", defaults.poolSize, 50)
    def value(key: String, default: String): String =
      lookup(key).map(_.trim).filter(_.nonEmpty).getOrElse(default)
    (port, pool) match
      case (Right(p), Right(size)) =>
        Right(
          PostgresConfig(
            host = value("DB_HOST", defaults.host),
            port = p,
            database = value("POSTGRES_DB", defaults.database),
            user = value("POSTGRES_USER", defaults.user),
            password = lookup("POSTGRES_PASSWORD").filter(_.nonEmpty).getOrElse(defaults.password),
            poolSize = size
          )
        )
      case _ => Left(port.left.toSeq.toList ++ pool.left.toSeq.toList)

  private def boundedInt(
      lookup: String => Option[String],
      key: String,
      default: Int,
      max: Int
  ): Either[String, Int] =
    lookup(key).map(_.trim).filter(_.nonEmpty) match
      case None        => Right(default)
      case Some(value) =>
        value.toIntOption
          .filter(n => n >= 1 && n <= max)
          .toRight(s"$key must be an integer between 1 and $max")
