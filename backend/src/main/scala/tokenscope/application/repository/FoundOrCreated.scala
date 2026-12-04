package tokenscope.application.repository

final case class FoundOrCreated[A](value: A, created: Boolean)
