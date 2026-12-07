# Guide pour l'évaluation

TokenScope suit la consommation de tokens des outils d'IA (Claude Code, Codex) et en calcule le coût. Ce guide indique où regarder et comment tester en quelques minutes.

## Liens

| | |
|---|---|
| **Application déployée** | <https://tokenscope.romdev.cloud> |
| API interactive (Swagger) | <https://tokenscope.romdev.cloud/docs> |
| Contributeurs | [CONTRIBUTORS.md](CONTRIBUTORS.md) |
| Présentation, installation, exemples d'API | [README.md](README.md) |

## Tester sur le site déployé (2 minutes)

1. Ouvrir le site, **créer un compte** (identifiant et mot de passe libres ; les mots de passe ne sont pas hachés, par choix de simplicité : n'en réutilisez pas un important).
2. Settings, panneau Telemetry : activer la réception et copier les réglages affichés, qui contiennent le jeton du compte.
3. Sur un compte vide (Dashboard ou Requests), « Load demo data » charge un jeu de démonstration, toujours étiqueté `DEMO`. Rien n'est chargé automatiquement.
4. Requests : historique filtrable (période, projet, modèle, source), tri, export CSV, création et modification.

L'import local ne trouve rien sur le site : le serveur n'a pas accès aux journaux de votre poste.

## Tester en local

```bash
docker compose up --build -d --wait     # interface : http://localhost:3000, API : http://localhost:8080
cd backend && sbt test                  # tests unitaires, concurrence, API (sans Docker)
cd backend && sbt it/test               # tests PostgreSQL (Docker requis)
```

Sans Docker : `cd backend && STORAGE=memory sbt run`. Le détail est dans le [README](README.md).

## Import local ou télémétrie : la différence

Deux canaux alimentent les mêmes statistiques. Leurs lignes portent des sources distinctes, visibles dans Requests (« Claude Code (local import) » et « Claude Code (telemetry) »).

- **Import local** : bouton « Sync local sessions ». Lit les journaux `~/.claude` et `~/.codex` de la machine du backend, avec l'historique passé, et crée un projet par dossier de travail.
- **Télémétrie** : la CLI envoie chaque appel au fur et à mesure, vers le backend de votre choix, y compris distant. Elle ne transmet pas le dossier de travail : tout va dans le projet « Telemetry », sauf si un projet est choisi dans Settings.
- Utiliser **un seul canal par outil**, sinon un même appel est compté deux fois.

Tableau comparatif et parcours de test pas à pas : [docs/telemetry.md](docs/telemetry.md).

## Où est quoi

| Sujet évalué | Où regarder |
|---|---|
| Concurrence | Tests A à H : `backend/src/test` (mémoire) et `backend/integration-tests` (PostgreSQL) ; règles commentées dans `TelemetryService.scala`, `ImportService.scala` ; explications dans le README |
| Fonctions pures | `backend/src/main/scala/tokenscope/domain/` (coût, normalisation des tokens, validation, analyse des journaux) |
| Architecture et dépendances | [docs/architecture.md](docs/architecture.md) |
| Conventions Scala | [Scala.md](Scala.md) |
| Spécification | [docs/PRD.md](docs/PRD.md) |
| Télémétrie OTLP | [docs/telemetry.md](docs/telemetry.md) |
| Déploiement serveur | [docs/deployment.md](docs/deployment.md) |
