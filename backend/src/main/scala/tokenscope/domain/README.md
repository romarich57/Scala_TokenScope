# `domain` — métier pur

Le cœur de TokenScope : les types métier et toutes les règles de calcul, écrits en **fonctions pures** (mêmes entrées ⇒ même résultat, aucun effet de bord).

## Organisation

| Sous-package | Contenu |
|---|---|
| `model/` | Entités immuables, identifiants typés et UUID v5, filtres, pagination et tri |
| `error/` | Erreurs métier regroupées dans `AppError` : `Validation`, `ProjectNotFound`, `VersionConflict`, etc. |
| `validation/` | Validation pure des entrées, retournant `Either[AppError.Validation, A]` ; l'existence des références sera vérifiée par les services |
| `pricing/` | Calcul exact des coûts et arrondi final à 12 décimales ; un tarif de cache manquant rend le coût indisponible si le compteur correspondant est non nul (PRD FR-05) |
| `analytics/` | Résumé, séries par jour UTC, répartitions, statistiques de tous les projets et Top N. Les sommes de tokens du rapport utilisent `BigInt` pour rester exactes même si plusieurs consommations dépassent cumulativement un `Long`. |
| `ingest/` | Parseurs de métadonnées Claude Code et Codex, normalisation des compteurs et préparation des entités d'import (PRD FR-11) |

## Règles

- Aucun import de `zio.*`, `zio.http.*`, `java.sql.*`, `java.nio.file.*`, ni de `tokenscope.application`, `tokenscope.infrastructure` ou `tokenscope.api`. Seule exception : `ingest/` peut utiliser les décodeurs JSON purs de `zio.json`. Ils ignorent les champs de conversation.
- Pas d'horloge système ni d'UUID aléatoire : l'instant courant ou l'identifiant sont **passés en paramètre** par la couche `application`.
- Une donnée inconnue est un `Option`, jamais `0`.
- Chaque fonction publique est testée dans `src/test/scala/tokenscope/domain/`.
