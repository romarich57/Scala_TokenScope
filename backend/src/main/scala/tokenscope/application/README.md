# `application` — cas d'usage

Orchestre le métier : enchaîne validation, vérifications, calculs du `domain` et accès aux données, dans des effets ZIO. C'est ici que sont **définis** les contrats d'accès aux données, mais pas leur implémentation.

## Organisation

| Sous-package | Contenu |
|---|---|
| `repository/` | Contrats (`trait`) d'accès aux données : `AIRequestRepository`, `ProjectRepository`, `ModelRepository`, `ProviderRepository`. Ce sont les « ports » : `infrastructure` les implémente |
| `service/` (à venir) | Cas d'usage : `RequestService` (CRUD), `StatsService`, `ProjectService`, `ModelService`, `ImportService` (P1) |

## Règles

- Dépend uniquement de `domain` et de ZIO.
- Aucun SQL, JDBC, accès fichier, ZIO HTTP ni JSON : ces détails appartiennent à `infrastructure` et à `api`.
- Les services reçoivent leurs dépendances (repositories, `Clock`, `Random`) par `ZLayer`, ce qui permet de les tester avec l'implémentation en mémoire.
- Les erreurs retournées sont les erreurs métier typées du `domain`, jamais des exceptions techniques brutes.
