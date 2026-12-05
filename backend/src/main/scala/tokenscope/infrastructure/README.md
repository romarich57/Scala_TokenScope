# `infrastructure` — accès aux données et au monde extérieur

Implémente les contrats définis dans `application/repository/` avec de vraies technologies, et isole tout ce qui touche au système : base de données, fichiers, variables d'environnement.

## Organisation

| Sous-package | Contenu | État |
|---|---|---|
| `config/` | `AppConfig` : lecture et validation des variables d'environnement | ✅ existe |
| `persistence/memory/` | Les quatre repositories partagent un `Ref[Store]`. Utilisés en mode `STORAGE=memory`, dans les tests de contrat, de concurrence et d'API | ✅ existe |
| `persistence/postgres/` | Repositories JDBC, pool HikariCP borné, migrations Flyway au démarrage et contrôle de disponibilité. Utilisés par `STORAGE=postgres` | ✅ existe |
| `ingest/` | Parcours en lecture seule des sous-dossiers de session et lecture JSONL en flux, limitée à la taille observée. Les liens symboliques du parcours sont ignorés. | ✅ existe |

## Règles

- Aucune règle métier : une implémentation ne fait que stocker, relire et traduire des données.
- Les deux implémentations de `persistence/` respectent exactement le même contrat et passent la même suite de tests (PRD §17.3).
- Tout appel JDBC ou fichier est encapsulé dans `ZIO.attemptBlocking` ; les ressources sont acquises avec `ZIO.acquireRelease` ou un `Scope`.
- Ne dépend jamais de `api`.

PostgreSQL stocke les instants à la microseconde. Le repository tronque les instants à cette précision lors d'une écriture et conserve la sémantique `[from, to)` à la lecture. Le mode mémoire garde la précision native d'`Instant`.
