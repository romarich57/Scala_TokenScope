package tokenscope.application.ingest

import java.time.Instant
import tokenscope.application.repository.*
import tokenscope.domain.error.AppError
import tokenscope.domain.ingest.{ImportedProject, ImportedUsage}
import tokenscope.domain.model.*
import tokenscope.domain.pricing.CostCalculator
import zio.{Chunk, IO, ZIO}

/** Counters accumulated per file, then per source, for the import report. */
private[application] final case class ImportCounts(
    imported: Long = 0,
    duplicates: Long = 0,
    invalidLines: Long = 0,
    projectsCreated: Long = 0,
    modelsCreated: Long = 0
):
  def +(other: ImportCounts): ImportCounts =
    ImportCounts(
      imported + other.imported,
      duplicates + other.duplicates,
      invalidLines + other.invalidLines,
      projectsCreated + other.projectsCreated,
      modelsCreated + other.modelsCreated
    )

/** Persists one batch (at most 500 entries) of parsed log entries. */
/** Persists one batch (at most 500 entries) of parsed log entries for a given user. */
private[application] final class ImportBatch(
    projects: ProjectRepository,
    models: ModelRepository,
    requests: AIRequestRepository
):
  def persist(
      userId: UserId,
      entries: Chunk[ImportedUsage],
      provider: ProviderId,
      now: Instant
  ): IO[AppError, ImportCounts] =
    // Resolve each distinct association once per bounded batch, using the stored model prices.
    // Projects and models are found or created atomically by the repositories, so files of the
    // same directory imported in parallel share one project. Each row's UUID v5 comes from the user
    // and its deduplication key: re-reading a file yields the same IDs, which the insertion skips,
    // while another user importing the same file gets rows of their own.
    for
      owners <- ZIO
        .foreach(entries.map(_.projectPath).distinct)(path =>
          projects
            .findOrCreateByPath(userId, path, ImportedProject.nameFromPath(path), now)
            .map(path -> _)
        )
        .map(_.toMap)
      catalog <- ZIO
        .foreach(entries.map(_.modelIdentifier).distinct)(identifier =>
          models.findOrCreate(provider, identifier, now).map(identifier -> _)
        )
        .map(_.toMap)
      rows = entries.map { entry =>
        val model = catalog(entry.modelIdentifier).value
        AIRequest(
          RequestId(DeterministicUuid.from(s"${userId.value}:${entry.dedupKey}")),
          userId,
          owners(entry.projectPath).value.id,
          model.id,
          Some(entry.usage),
          model.pricing,
          CostCalculator.computeCost(Some(entry.usage), model.pricing),
          None,
          if entry.isError then RequestStatus.Error else RequestStatus.Success,
          entry.tool.source,
          entry.occurredAt,
          now,
          now,
          1
        )
      }
      inserted <- requests.insertAllIgnoringDuplicates(rows)
    yield ImportCounts(
      imported = inserted.toLong,
      duplicates = (rows.size - inserted).toLong,
      projectsCreated = owners.valuesIterator.count(_.created).toLong,
      modelsCreated = catalog.valuesIterator.count(_.created).toLong
    )
