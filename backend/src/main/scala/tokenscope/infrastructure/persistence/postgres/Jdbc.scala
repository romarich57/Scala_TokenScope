package tokenscope.infrastructure.persistence.postgres

import java.sql.{Connection, PreparedStatement, ResultSet, Types}
import java.time.{Instant, OffsetDateTime}
import java.time.ZoneOffset.UTC
import java.util.UUID
import java.time.temporal.ChronoUnit.MICROS
import scala.util.Using
import tokenscope.domain.model.ModelPricing

private[postgres] object Jdbc:
  type Bind = PreparedStatement => Unit

  val noParameters: Bind = _ => ()

  def query[A](connection: Connection, sql: String)(bind: Bind)(read: ResultSet => A): A =
    Using.resource(connection.prepareStatement(sql)) { statement =>
      bind(statement)
      Using.resource(statement.executeQuery())(read)
    }

  def execute(connection: Connection, sql: String)(bind: Bind): Int =
    Using.resource(connection.prepareStatement(sql)) { statement =>
      bind(statement)
      statement.executeUpdate()
    }

  def all[A](rows: ResultSet)(read: ResultSet => A): List[A] =
    Iterator.continually(rows).takeWhile(_.next()).map(read).toList

  def first[A](rows: ResultSet)(read: ResultSet => A): Option[A] =
    Option.when(rows.next())(read(rows))

  def inserted[A](rows: ResultSet)(read: ResultSet => A): A =
    first(rows)(read).getOrElse(throw IllegalStateException("Expected one row from PostgreSQL"))

  def uuid(rows: ResultSet, column: String): UUID = rows.getObject(column, classOf[UUID])

  def instant(rows: ResultSet, column: String): Instant =
    rows.getObject(column, classOf[OffsetDateTime]).toInstant

  def instant(statement: PreparedStatement, index: Int, value: Instant): Unit =
    statement.setObject(index, value.atOffset(UTC))

  def writeInstant(statement: PreparedStatement, index: Int, value: Instant): Unit =
    instant(statement, index, value.truncatedTo(MICROS))

  def optionalString(statement: PreparedStatement, index: Int, value: Option[String]): Unit =
    value.fold(statement.setNull(index, Types.VARCHAR))(statement.setString(index, _))

  def optionalLong(statement: PreparedStatement, index: Int, value: Option[Long]): Unit =
    value.fold(statement.setNull(index, Types.BIGINT))(statement.setLong(index, _))

  def optionalLong(rows: ResultSet, column: String): Option[Long] =
    Option(rows.getObject(column, classOf[java.lang.Long])).map(_.longValue())

  def decimal(statement: PreparedStatement, index: Int, value: Option[BigDecimal]): Unit =
    value.fold(statement.setNull(index, Types.NUMERIC))(v =>
      statement.setBigDecimal(index, v.bigDecimal)
    )

  def decimal(rows: ResultSet, column: String): Option[BigDecimal] =
    Option(rows.getBigDecimal(column)).map(BigDecimal.exact)

  def prices(statement: PreparedStatement, start: Int, value: Option[ModelPricing]): Unit =
    decimal(statement, start, value.map(_.inputPricePerMillion))
    decimal(statement, start + 1, value.map(_.outputPricePerMillion))
    decimal(statement, start + 2, value.flatMap(_.cacheReadPricePerMillion))
    decimal(statement, start + 3, value.flatMap(_.cacheWritePricePerMillion))
