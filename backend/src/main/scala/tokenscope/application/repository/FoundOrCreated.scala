package tokenscope.application.repository

/** Result of a lookup-or-insert. `created` lets the import report how many rows it added. */
final case class FoundOrCreated[A](value: A, created: Boolean)
