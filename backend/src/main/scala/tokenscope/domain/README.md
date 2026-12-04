# `domain` — métier pur

Le cœur de TokenScope : les types métier et toutes les règles de calcul, écrits en **fonctions pures** (mêmes entrées ⇒ même résultat, aucun effet de bord).

## Organisation

| Sous-package | Contenu |
|---|---|
| `model/` | Entités immuables, identifiants typés et UUID v5, filtres, pagination et tri |
| `error/` | Erreurs métier regroupées dans `AppError` : `Validation`, `ProjectNotFound`, `VersionConflict`, etc. |
| `validation/` | Validation pure des entrées, retournant `Either[AppError.Validation, A]` ; l'existence des références sera vérifiée par les services |
| `pricing/` (à venir) | Calcul des coûts (`computeCost`), en `BigDecimal`, cache compris (PRD FR-05) |
| `analytics/` (à venir) | Statistiques du dashboard, séries temporelles et Top N |
| `ingest/` (à venir) | Analyse d'une ligne de journal Claude Code ou Codex et normalisation des tokens (PRD FR-11) |

## Règles

- Aucun import de `zio.*`, `zio.http.*`, `java.sql.*`, `java.nio.file.*`, ni de `tokenscope.application`, `tokenscope.infrastructure` ou `tokenscope.api`.
- Pas d'horloge système ni d'UUID aléatoire : l'instant courant ou l'identifiant sont **passés en paramètre** par la couche `application`.
- Une donnée inconnue est un `Option`, jamais `0`.
- Chaque fonction publique est testée dans `src/test/scala/tokenscope/domain/`.
