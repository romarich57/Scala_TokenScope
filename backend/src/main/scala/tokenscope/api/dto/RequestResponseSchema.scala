package tokenscope.api.dto

import scala.collection.immutable.ListMap
import zio.schema.{Schema, TypeId}

private[dto] object RequestResponseSchema:
  private type Record = ListMap[String, Any]

  private final case class Column[A](
      name: String,
      schema: Schema[A],
      decode: PartialFunction[Any, A],
      extract: RequestResponse => A
  ):
    def read(record: ListMap[String, ?]): Either[String, A] =
      record.get(name).flatMap(decode.lift).toRight(s"Invalid field: $name")

    def field: Schema.Field[ListMap[String, ?], A] =
      Schema.Field(
        name,
        schema,
        get0 = record =>
          read(record).fold(
            error => throw IllegalStateException(error),
            identity
          ),
        set0 = (record, value) => record.updated(name, value)
      )

    def entry(row: RequestResponse): (String, Any) = name -> extract(row)

  private def string(name: String, get: RequestResponse => String): Column[String] =
    Column(name, Schema[String], { case value: String => value }, get)

  private def long(name: String, get: RequestResponse => Long): Column[Long] =
    Column(name, Schema[Long], { case value: Long => value }, get)

  private def optionalString(
      name: String,
      get: RequestResponse => Option[String]
  ): Column[Option[String]] =
    Column(
      name,
      Schema[Option[String]],
      { case Some(value: String) => Some(value); case None => None },
      get
    )

  private def optionalLong(
      name: String,
      get: RequestResponse => Option[Long]
  ): Column[Option[Long]] =
    Column(
      name,
      Schema[Option[Long]],
      { case Some(value: Long) => Some(value); case None => None },
      get
    )

  // The HTTP contract is flat and exceeds the arity supported by ZIO Schema's typed case-class constructors.
  private val id = string("id", _.id)
  private val projectId = string("projectId", _.projectId)
  private val projectName = string("projectName", _.projectName)
  private val modelId = string("modelId", _.modelId)
  private val modelIdentifier = string("modelIdentifier", _.modelIdentifier)
  private val modelName = string("modelName", _.modelName)
  private val providerId = string("providerId", _.providerId)
  private val providerSlug = string("providerSlug", _.providerSlug)
  private val providerName = string("providerName", _.providerName)
  private val inputTokens = optionalLong("inputTokens", _.inputTokens)
  private val outputTokens = optionalLong("outputTokens", _.outputTokens)
  private val cacheReadTokens = optionalLong("cacheReadTokens", _.cacheReadTokens)
  private val cacheWriteTokens = optionalLong("cacheWriteTokens", _.cacheWriteTokens)
  private val totalTokens = optionalLong("totalTokens", _.totalTokens)
  private val inputPricePerMillion = optionalString("inputPricePerMillion", _.inputPricePerMillion)
  private val outputPricePerMillion =
    optionalString("outputPricePerMillion", _.outputPricePerMillion)
  private val cacheReadPricePerMillion =
    optionalString("cacheReadPricePerMillion", _.cacheReadPricePerMillion)
  private val cacheWritePricePerMillion =
    optionalString("cacheWritePricePerMillion", _.cacheWritePricePerMillion)
  private val costUsd = optionalString("costUsd", _.costUsd)
  private val latencyMs = optionalLong("latencyMs", _.latencyMs)
  private val status = string("status", _.status)
  private val source = string("source", _.source)
  private val occurredAt = string("occurredAt", _.occurredAt)
  private val createdAt = string("createdAt", _.createdAt)
  private val updatedAt = string("updatedAt", _.updatedAt)
  private val version = long("version", _.version)

  private val columns: List[Column[?]] = List(
    id,
    projectId,
    projectName,
    modelId,
    modelIdentifier,
    modelName,
    providerId,
    providerSlug,
    providerName,
    inputTokens,
    outputTokens,
    cacheReadTokens,
    cacheWriteTokens,
    totalTokens,
    inputPricePerMillion,
    outputPricePerMillion,
    cacheReadPricePerMillion,
    cacheWritePricePerMillion,
    costUsd,
    latencyMs,
    status,
    source,
    occurredAt,
    createdAt,
    updatedAt,
    version
  )

  val value: Schema[RequestResponse] =
    Schema
      .record(TypeId.fromTypeName("RequestResponse"), columns.map(_.field)*)
      .transformOrFail(decode, row => Right(ListMap.from(columns.map(_.entry(row))): Record))

  private def decode(record: ListMap[String, ?]): Either[String, RequestResponse] =
    for
      idValue <- id.read(record)
      projectIdValue <- projectId.read(record)
      projectNameValue <- projectName.read(record)
      modelIdValue <- modelId.read(record)
      modelIdentifierValue <- modelIdentifier.read(record)
      modelNameValue <- modelName.read(record)
      providerIdValue <- providerId.read(record)
      providerSlugValue <- providerSlug.read(record)
      providerNameValue <- providerName.read(record)
      inputTokensValue <- inputTokens.read(record)
      outputTokensValue <- outputTokens.read(record)
      cacheReadTokensValue <- cacheReadTokens.read(record)
      cacheWriteTokensValue <- cacheWriteTokens.read(record)
      totalTokensValue <- totalTokens.read(record)
      inputPricePerMillionValue <- inputPricePerMillion.read(record)
      outputPricePerMillionValue <- outputPricePerMillion.read(record)
      cacheReadPricePerMillionValue <- cacheReadPricePerMillion.read(record)
      cacheWritePricePerMillionValue <- cacheWritePricePerMillion.read(record)
      costUsdValue <- costUsd.read(record)
      latencyMsValue <- latencyMs.read(record)
      statusValue <- status.read(record)
      sourceValue <- source.read(record)
      occurredAtValue <- occurredAt.read(record)
      createdAtValue <- createdAt.read(record)
      updatedAtValue <- updatedAt.read(record)
      versionValue <- version.read(record)
    yield RequestResponse(
      idValue,
      projectIdValue,
      projectNameValue,
      modelIdValue,
      modelIdentifierValue,
      modelNameValue,
      providerIdValue,
      providerSlugValue,
      providerNameValue,
      inputTokensValue,
      outputTokensValue,
      cacheReadTokensValue,
      cacheWriteTokensValue,
      totalTokensValue,
      inputPricePerMillionValue,
      outputPricePerMillionValue,
      cacheReadPricePerMillionValue,
      cacheWritePricePerMillionValue,
      costUsdValue,
      latencyMsValue,
      statusValue,
      sourceValue,
      occurredAtValue,
      createdAtValue,
      updatedAtValue,
      versionValue
    )
