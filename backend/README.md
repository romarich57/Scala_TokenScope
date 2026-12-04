# Backend TokenScope

API REST en Scala 3 avec ZIO et ZIO HTTP. Elle porte toute la logique métier : validation, calcul des coûts, statistiques, concurrence et persistance.

Architecture détaillée : [docs/architecture.md](../docs/architecture.md).

## Contenu du dossier

```text
backend/
├── build.sbt                 Versions, dépendances, sous-projets
├── .scalafmt.conf            Règles de formatage
├── project/                  Configuration de sbt (version, plugins) — pas de code applicatif
├── src/
│   ├── main/scala/tokenscope/
│   │   ├── Main.scala        Point d'entrée : charge la configuration et démarre le serveur
│   │   ├── AppLayers.scala   Assemblage du stockage et des services
│   │   ├── domain/           Métier pur (types, calculs, règles)
│   │   ├── application/      Cas d'usage et contrats d'accès aux données
│   │   ├── infrastructure/   PostgreSQL, mémoire, fichiers, configuration
│   │   └── api/              Endpoints HTTP, JSON, Swagger
│   └── test/scala/tokenscope/   Tests, même arborescence que main/
├── integration-tests/        Tests sur un vrai PostgreSQL (Testcontainers, nécessite Docker)
└── target/                   Généré par sbt, ignoré par Git
```

Chaque couche contient un `README.md` qui décrit son rôle et ses interdits.

## Prérequis

- JDK 21 ou plus récent
- sbt 1.13 (installé par exemple avec `brew install sbt` ; le lanceur télécharge la version fixée dans `project/build.properties`)
- Aucun Docker requis en mode mémoire. Pour le stockage PostgreSQL, une base accessible est nécessaire. Docker est requis pour les tests d'intégration avec Testcontainers.

## Commandes

| Objectif | Commande |
|---|---|
| Lancer l'API en mémoire, sans base | `STORAGE=memory sbt run` |
| Lancer l'API avec une base PostgreSQL existante | `STORAGE=postgres sbt run` |
| Choisir le port | `SERVER_PORT=18080 STORAGE=memory sbt run` |
| Tests unitaires, de concurrence et d'API en mémoire | `sbt test` |
| Tests d'intégration sur PostgreSQL 18 | `sbt it/test` |
| Assembler le JAR autonome | `sbt assembly` → `target/scala-3.10.1/tokenscope.jar` |
| Vérification complète du backend mémoire | `sbt -batch clean compile test scalafmtCheckAll scalafmtSbtCheck` |
| Vérifier le formatage | `sbt scalafmtCheckAll scalafmtSbtCheck` |
| Formater | `sbt scalafmtAll scalafmtSbt` |

Une fois l'API démarrée :

- `http://localhost:8080/health` renvoie `{"status":"UP"}` ;
- `http://localhost:8080/health/ready` renvoie `{"status":"UP","storage":"memory"}` ;
- `http://localhost:8080/docs` affiche Swagger UI ; le contrat est aussi accessible sur `/openapi.json`.

L'API `/api/v1` expose les projets, fournisseurs, modèles, consommations et statistiques.
Les consommations peuvent être exportées via `GET /api/v1/requests/export/csv`.
La démonstration est chargée uniquement sur demande :

```bash
curl -fsS -X POST http://localhost:8080/api/v1/demo/load
```

Le catalogue initial est chargé au démarrage. Les données mémoire, dont celles de démonstration, sont perdues à l'arrêt du serveur. En mode PostgreSQL, les migrations sont appliquées automatiquement et les données restent dans la base après un redémarrage. `/health/ready` vérifie la connexion en mode PostgreSQL.

Depuis la racine, `docker compose up --build -d` démarre PostgreSQL et le JAR sur le réseau interne de Compose. Pour charger la démo, exécuter `./scripts/seed-demo.sh`. Le script utilise la variable d'environnement `BACKEND_PORT` ou 8080 par défaut ; si le port est défini uniquement dans `.env`, passer aussi ce port au script.

Le coût en base utilise `NUMERIC(35,12)`, au lieu de la précision initiale du [PRD §9.4](../docs/PRD.md#94-table-ai_requests). Ce format couvre les coûts calculables pour toutes les quantités de tokens et tous les tarifs autorisés.

## Variables d'environnement

| Variable | Valeurs | Défaut |
|---|---|---|
| `SERVER_PORT` | 1 à 65535 | `8080` |
| `SERVER_HOST` | `127.0.0.1` ou `0.0.0.0` (écoute interne du conteneur) | `127.0.0.1` |
| `BACKEND_PORT` | Port hôte pour Compose et le script de démonstration | `8080` |
| `STORAGE` | `memory` ou `postgres` | `postgres` |
| `CORS_ALLOWED_ORIGINS` | Origines HTTP(S) séparées par une virgule | `http://localhost:3000,http://localhost:5173` |
| `DB_HOST`, `DB_PORT` | Hôte et port de PostgreSQL | `localhost`, `5432` |
| `POSTGRES_DB`, `POSTGRES_USER` | Base et utilisateur PostgreSQL | `tokenscope`, `tokenscope` |
| `POSTGRES_PASSWORD` | Mot de passe PostgreSQL | `tokenscope_local` (local uniquement) |
| `DB_POOL_SIZE` | Nombre maximal de connexions (1 à 50) | `10` |

Une valeur invalide empêche le démarrage, avec un message qui liste toutes les erreurs.
