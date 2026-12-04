package tokenscope.domain.model

import java.time.Instant

final case class Provider(id: ProviderId, name: String, slug: String, createdAt: Instant)
