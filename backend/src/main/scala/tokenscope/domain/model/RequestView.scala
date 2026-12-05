package tokenscope.domain.model

final case class RequestView(
    request: AIRequest,
    projectName: String,
    providerId: ProviderId,
    providerSlug: String,
    providerName: String,
    modelIdentifier: String,
    modelName: String
)
