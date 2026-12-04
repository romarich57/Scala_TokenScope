# `infrastructure` — accès aux données et au monde extérieur

Implémente les contrats définis dans `application/repository/` avec de vraies technologies, et isole tout ce qui touche au système : base de données, fichiers, variables d'environnement.

## Organisation

| Sous-package | Contenu | État |
|---|---|---|
| `config/` | `AppConfig` : lecture et validation des variables d'environnement | ✅ existe |
| `persistence/memory/` | Les quatre repositories partagent un `Ref[Store]`. Exercés par la suite de contrat et les tests de concurrence ; branchement de `STORAGE=memory` à venir | ✅ existe |
| `persistence/postgres/` | Repositories JDBC, pool HikariCP, migrations Flyway. Utilisé par `STORAGE=postgres` | à venir |
| `ingest/` | Parcours de `~/.claude` et `~/.codex`, lecture des fichiers JSONL en streaming. L'analyse de chaque ligne est déléguée à `domain/ingest/` | P1 |

## Règles

- Aucune règle métier : une implémentation ne fait que stocker, relire et traduire des données.
- Les deux implémentations de `persistence/` respectent exactement le même contrat et passent la même suite de tests (PRD §17.3).
- Tout appel JDBC ou fichier est encapsulé dans `ZIO.attemptBlocking` ; les ressources sont acquises avec `ZIO.acquireRelease` ou un `Scope`.
- Ne dépend jamais de `api`.
