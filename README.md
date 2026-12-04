# TokenScope

**Suivez votre consommation de tokens IA et son coût, en local.**

TokenScope centralise les consommations de modèles d'IA (OpenAI, Anthropic, modèles locaux, etc.) et calcule leur coût estimé. Le backend peut importer les métadonnées d'usage des sessions locales Claude Code et Codex. Le tableau de bord est à venir.

Projet universitaire de programmation fonctionnelle en Scala.

> **État du projet :** l'API gère en mémoire ou sur PostgreSQL les consommations, le catalogue, les projets et les statistiques. Elle propose l'import local, l'export CSV et des données de démonstration à charger sur demande. Le frontend reste à réaliser. Ce README sera complété selon le [PRD §19](docs/PRD.md#19-readme-attendu).

## Organisation du repository

| Dossier ou fichier | Rôle |
|---|---|
| [`backend/`](backend/) | API REST Scala 3 + ZIO : **toute la logique métier** |
| [`frontend/`](frontend/) | Interface React : **affichage uniquement** |
| [`docs/architecture.md`](docs/architecture.md) | Architecture : couches, dépendances, où placer quoi. **À lire en premier** |
| [`docs/PRD.md`](docs/PRD.md) | Spécification fonctionnelle et technique complète |
| [`AGENTS.md`](AGENTS.md), [`CLAUDE.md`](CLAUDE.md), [`Scala.md`](Scala.md) | Règles de développement, pour les humains comme pour les agents IA |

```text
frontend (affichage) ──HTTP──▶ backend/api ──▶ application ──▶ domain (règles pures)
                                                     ▲
                                  infrastructure ────┘ (PostgreSQL, mémoire, fichiers)
```

## Démarrage rapide

Avec Docker et Docker Compose, lancer PostgreSQL et l'API depuis la racine :

```bash
docker compose up --build -d
./scripts/seed-demo.sh       # facultatif
```

Le backend est publié uniquement sur `127.0.0.1:8080`. La base n'a pas de port publié. Si le port est occupé, utiliser `BACKEND_PORT=18080` pour Compose et le script, ou le renseigner dans `.env` pour Compose. Un `docker compose down` conserve le volume ; l'option `-v` efface la base locale.

Sans Docker, avec JDK 21+ et sbt :

```bash
cd backend
STORAGE=memory sbt run     # API sur http://localhost:8080, sans base de données
sbt test                   # tests unitaires, de concurrence et d'API en mémoire
```

- Santé : <http://localhost:8080/health>
- Stockage prêt : <http://localhost:8080/health/ready>
- Documentation interactive de l'API : <http://localhost:8080/docs>
- Contrat OpenAPI : <http://localhost:8080/openapi.json>

Pour utiliser une base PostgreSQL existante, voir [la configuration du backend](backend/README.md#variables-denvironnement). Le frontend reste à venir.

Pour importer l'usage des outils installés, appeler `POST /api/v1/imports/local`. Les fichiers d'authentification ne sont jamais ouverts et seuls les compteurs et métadonnées sont importés. Voir [l'import des sessions locales](backend/README.md#import-des-sessions-locales) pour les chemins et l'activation facultative de la synchronisation périodique.
