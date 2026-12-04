package tokenscope.domain.model

import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets.UTF_8
import java.security.MessageDigest
import java.util.UUID

object DeterministicUuid:
  // Keep this namespace stable: changing it would break deduplication and catalogue IDs.
  private val namespace = UUID.fromString("153a3d6c-5f2a-4f8e-971b-8c586312f97e")

  def from(name: String): UUID =
    val namespaceBytes =
      ByteBuffer
        .allocate(16)
        .putLong(namespace.getMostSignificantBits)
        .putLong(namespace.getLeastSignificantBits)
    val digest = MessageDigest.getInstance("SHA-1")
    digest.update(namespaceBytes.array())
    val bytes = ByteBuffer.wrap(digest.digest(name.getBytes(UTF_8)))
    // RFC 9562: retain the hash bits except for the version and variant markers.
    val high = (bytes.getLong() & 0xffffffffffff0fffL) | 0x5000L
    val low = (bytes.getLong() & 0x3fffffffffffffffL) | Long.MinValue
    new UUID(high, low)
