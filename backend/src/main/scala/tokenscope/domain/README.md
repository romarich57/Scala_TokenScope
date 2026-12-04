# `domain` — métier pur

Le cœur de TokenScope : les types métier et toutes les règles de calcul, écrits en **fonctions pures** (mêmes entrées ⇒ même résultat, aucun effet de bord).

## Organisation prévue

| Sous-package | Contenu |
|---|---|
| `model/` | Types métier immutables : `AIRequest`, `TokenUsage`, `ModelPricing`, `Project`, `Provider`, `Model`, `RequestStatus`, `RequestSource`, `RequestFilters` |
| `error/` | Erreurs métier sous forme d'ADT (`enum`) : `ValidationError`, `ProjectNotFound`, `VersionConflict`, ... |
| `validation/` | Validation des entrées, retournant `Either[ValidationError, A]` |
| `pricing/` | Calcul des coûts (`computeCost`), en `BigDecimal`, cache compris (PRD FR-05) |
| `analytics/` | Statistiques du dashboard, séries temporelles, Top N (`groupBy`, `foldLeft`, `sortBy`) |
| `ingest/` | Analyse d'une ligne de journal Claude Code ou Codex → `ImportedUsage`, normalisation des tokens, UUID v5 (PRD FR-11) |

## Règles

- Aucun import de `zio.*`, `zio.http.*`, `java.sql.*`, `java.nio.file.*`, ni de `tokenscope.application`, `tokenscope.infrastructure` ou `tokenscope.api`.
- Pas d'horloge système ni d'UUID aléatoire : l'instant courant ou l'identifiant sont **passés en paramètre** par la couche `application`.
- Une donnée inconnue est un `Option`, jamais `0`.
- Chaque fonction publique est testée dans `src/test/scala/tokenscope/domain/`.
