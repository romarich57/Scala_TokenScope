package tokenscope.api

import zio.http.MediaType
import zio.http.codec.{BinaryCodecWithSchema, HttpContentCodec, PathCodec, TextBinaryCodec}
import zio.schema.Schema

private[api] object ApiWire:
  val prefix: PathCodec[Unit] = PathCodec.literal("api") / "v1"
  val json: MediaType = MediaType.application.json

  def rawText(mediaType: MediaType): HttpContentCodec[String] =
    HttpContentCodec.from(
      mediaType -> BinaryCodecWithSchema(TextBinaryCodec.fromSchema[String], Schema[String])
    )
