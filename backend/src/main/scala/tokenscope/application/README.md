# `application` — cas d'usage

Orchestre le métier : enchaîne validation, vérifications, calculs du `domain` et accès aux données, dans des effets ZIO. C'est ici que sont **définis** les contrats d'accès aux données, mais pas leur implémentation.

## Organisation

| Sous-package | Contenu |
|---|---|
| `repository/` | Contrats (`trait`) d'accès aux données : `AuthRepository`, `AIRequestRepository`, `ProjectRepository`, `ModelRepository`, `ProviderRepository`. Ce sont les « ports » : `infrastructure` les implémente |
| `service/` | Comptes et sessions (`AuthService`, `SessionStore`), consommations, statistiques, projets, fournisseurs, modèles et coordination de l'import local |
| `ingest/` | Contrat de lecture des sessions, insertion des métadonnées par lot et rapport d'import |
| `catalog/` | Catalogue initial et amorçage idempotent sans écrasement des tarifs |
| `demo/` | Générateur déterministe et chargement explicite des consommations de source `DEMO` |

## Règles

- Dépend uniquement de `domain` et de ZIO.
- Aucun SQL, JDBC, accès fichier, ZIO HTTP ni JSON : ces détails appartiennent à `infrastructure` et à `api`.
- Les repositories sont injectés par `ZLayer`. L'heure et les UUID aléatoires viennent des services ZIO `Clock` et `Random`, pilotables dans les tests.
- Les erreurs retournées sont les erreurs métier typées du `domain`, jamais des exceptions techniques brutes.
