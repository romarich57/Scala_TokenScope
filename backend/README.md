# Backend TokenScope

API REST en Scala 3 avec ZIO et ZIO HTTP. Elle porte toute la logique métier : validation, calcul des coûts, statistiques, concurrence et persistance.

Pour installer et essayer l'API depuis un clone, suivre le [README racine](../README.md#installation-et-lancement). Ce document précise les commandes et la configuration propres au backend. Voir aussi [l'architecture](../docs/architecture.md).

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
│   ├── main/resources/db/migration/  Migrations Flyway embarquées dans le JAR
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
| Lancer l'API avec une base PostgreSQL existante | `STORAGE=postgres sbt run` (renseigner les variables `DB_*` et `POSTGRES_*`) |
| Choisir le port | `SERVER_PORT=18080 STORAGE=memory sbt run` |
| Tests unitaires, de concurrence et d'API en mémoire | `sbt test` |
| Tests d'intégration sur PostgreSQL 18 | `sbt it/test` |
| Assembler le JAR autonome | `sbt assembly` → `target/scala-3.10.1/tokenscope.jar` |
| Vérifier le backend sans base | `sbt -batch clean compile test scalafmtCheckAll scalafmtSbtCheck it/scalafmtCheckAll` |
| Vérifier le formatage | `sbt scalafmtCheckAll scalafmtSbtCheck it/scalafmtCheckAll` |
| Formater | `sbt scalafmtAll scalafmtSbt it/scalafmtAll` |

Une fois l'API démarrée :

- `http://localhost:8080/health` renvoie `{"status":"UP"}` ;
- `http://localhost:8080/health/ready` indique `memory` ou `postgres`, selon le stockage ; en mode PostgreSQL, une base inaccessible donne un statut HTTP `503` ;
- `http://localhost:8080/docs` affiche Swagger UI ; le contrat est aussi accessible sur `/openapi.json`.

L'API `/api/v1` expose les comptes, projets, fournisseurs, modèles, consommations et statistiques.
Les consommations peuvent être exportées via `GET /api/v1/requests/export/csv`.

Hors `POST /api/v1/auth/register` et `POST /api/v1/auth/login`, chaque route `/api/v1` exige le cookie HttpOnly `tokenscope_session` posé par la connexion, et répond 401 sans lui. Projets, consommations, statistiques, export, démonstration et import sont propres à chaque utilisateur ; le catalogue (fournisseurs, modèles, tarifs) est commun. Les mots de passe sont stockés et comparés en clair, et les sessions vivent en mémoire : un redémarrage déconnecte tous les utilisateurs. Le compte interne `system` possède les données antérieures à la migration V3 et ne peut pas se connecter.

La démonstration est chargée uniquement sur demande, dans le compte connecté :

```bash
COOKIES="$(mktemp)"
curl -fsS -c "$COOKIES" -H 'Content-Type: application/json' \
  -d '{"username":"moi","password":"mon-mot-de-passe"}' http://localhost:8080/api/v1/auth/login
curl -fsS -b "$COOKIES" -X POST http://localhost:8080/api/v1/demo/load
```

Le catalogue initial est chargé au démarrage. Les données mémoire, dont celles de démonstration, sont perdues à l'arrêt du serveur. En mode PostgreSQL, les migrations sont appliquées automatiquement et les données restent dans la base après un redémarrage. `/health/ready` vérifie la connexion en mode PostgreSQL.

Depuis la racine, `docker compose up --build -d` démarre PostgreSQL et le JAR sur le réseau interne de Compose. Pour charger la démo, exécuter `TOKENSCOPE_USERNAME=… TOKENSCOPE_PASSWORD=… ./scripts/seed-demo.sh` avec un compte existant. Le script utilise la variable d'environnement `BACKEND_PORT` ou 8080 par défaut ; si le port est défini uniquement dans `.env`, passer aussi ce port au script.

Le coût en base utilise `NUMERIC(35,12)`, au lieu de la précision initiale du [PRD §9.4](../docs/PRD.md#94-table-ai_requests). Ce format couvre les coûts calculables pour toutes les quantités de tokens et tous les tarifs autorisés.

## Import des sessions locales

```bash
curl -fsS -b "$COOKIES" -X POST http://localhost:8080/api/v1/imports/local
curl -fsS -b "$COOKIES" http://localhost:8080/api/v1/imports/local/status
```

L'import enregistre les sessions de la machine du backend dans le compte qui le lance. Les identifiants des lignes et des projets dérivent de l'utilisateur : deux comptes qui importent les mêmes fichiers obtiennent chacun leurs lignes. Les empreintes de fichiers et le dernier rapport sont aussi tenus par utilisateur. L'import périodique (`IMPORT_INTERVAL`) n'a pas d'utilisateur et enregistre dans le compte `system`, invisible dans l'interface.

Le rapport compte les fichiers effectivement analysés (`filesScanned`) séparément de ceux ignorés car inchangés (`filesSkippedUnchanged`). Un second import simultané reçoit `409 IMPORT_ALREADY_RUNNING`. Le statut expose `running`, `lastReport` et les sources détectées. Les empreintes de fichier (date de modification et taille) sont conservées en mémoire ; un redémarrage déclenche une relecture au prochain import. Les UUID stables empêchent une seconde insertion en PostgreSQL.

Les lignes importées portent la source `CLAUDE_CODE` ou `CODEX` ; celles reçues par télémétrie portent `CLAUDE_TELEMETRY` ou `CODEX_TELEMETRY`. Un même appel reçu par les deux canaux n'est pas rapproché : voir [docs/telemetry.md](../docs/telemetry.md) pour le choix du canal.

L'import ne traite que les métadonnées JSONL des sous-dossiers `projects/` et `sessions/`. Les fichiers d'authentification ne sont ni montés ni ouverts. Les lignes JSON invalides ou tronquées sont comptées et ignorées. Un fichier illisible n'interrompt pas l'import des autres fichiers : il reste éligible au prochain import, et ses lignes déjà enregistrées ne sont pas réinsérées. Sans `cwd` dans une entrée Claude Code, le projet de secours correspond au dossier du journal, dont le nom encodé ne permet pas de retrouver de manière fiable le chemin d'origine.

Sous Linux, pour lire des journaux privés dans Compose sans élargir leurs permissions, lancer avec `BACKEND_UID=$(id -u) BACKEND_GID=$(id -g) docker compose up --build -d` depuis un compte non root. Les montages restent en lecture seule. Sur Windows, utiliser les chemins d'hôte explicites dans `.env`.

Pour un outil accessible via un abonnement, le coût estimé correspond à l'équivalent au tarif API et ne représente pas ce qui a été facturé. Un modèle inconnu est créé sans tarif.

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
| `CLAUDE_HOME`, `CODEX_HOME` | Dossiers lus hors de Compose | `~/.claude`, `~/.codex` |
| `HOST_CLAUDE_DIR`, `HOST_CODEX_DIR` | Dossiers hôte dont seuls les sous-dossiers de sessions sont montés en lecture seule | `~/.claude`, `~/.codex` |
| `BACKEND_UID`, `BACKEND_GID` | Identité du processus non root sous Compose | `10001`, `10001` |
| `IMPORT_INTERVAL` | Vide pour désactiver ; sinon une durée d'au moins 30 s, p. ex. `5m` | vide |

Une valeur invalide empêche le démarrage, avec un message qui liste toutes les erreurs.

## Télémétrie

`POST /api/v1/telemetry/v1/logs` reçoit les lots OTLP/JSON relayés par le Collector (profil Compose `telemetry`). Le bearer est le jeton de télémétrie personnel de l'utilisateur ; la réception doit être activée pour son compte (`PUT /api/v1/telemetry/settings`, session requise). Le statut et les notifications SSE (`/api/v1/telemetry/status`, `/api/v1/telemetry/events`) sont propres à l'utilisateur connecté. La migration V5 stocke l'activation par utilisateur. Détails et limites : [docs/telemetry.md](../docs/telemetry.md).
