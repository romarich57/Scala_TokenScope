# TokenScope

**Suivez votre consommation de tokens IA et son coût estimé, sur votre machine.**

Les outils d'IA ne comptent pas tous les tokens de la même façon, et leurs historiques sont dispersés. TokenScope regroupe les consommations par projet, fournisseur et modèle. Il distingue les tokens d'entrée hors cache, de sortie, lus en cache et écrits en cache. Une quantité ou un tarif inconnu reste indisponible ; un coût nul signifie que les données connues aboutissent effectivement à zéro.

Projet universitaire de programmation fonctionnelle en Scala développé dans le cadre d'IG5.

## Fonctionnalités disponibles

- Créer et consulter les projets, lister les fournisseurs, ajouter des modèles et modifier leurs tarifs.
- Enregistrer, consulter, modifier et supprimer des consommations ; filtrer, trier et paginer l'historique.
- Calculer les coûts en USD et conserver le tarif utilisé pour chaque consommation. Pour un abonnement, il s'agit d'un équivalent au tarif API, pas du montant facturé.
- Produire des statistiques, des séries quotidiennes UTC, des classements Top N et un export CSV.
- Importer les métadonnées des sessions locales Claude Code et Codex, à la demande ou périodiquement.
- Charger un jeu de démonstration facultatif dont les consommations portent la source `DEMO`. Le rechargement ne crée pas de doublon.

**Frontend et captures d'écran : à venir.** Swagger UI permet d'essayer l'API dès maintenant.

## Architecture et technologies

Le module `api` traduit le contrat HTTP. `application` orchestre les opérations et définit les contrats de stockage ; `domain` contient le métier pur. `infrastructure` implémente la persistance et la lecture locale. [L'architecture détaillée](docs/architecture.md) explique l'organisation du dépôt.

Le backend utilise Scala 3, ZIO 2, ZIO HTTP, ZIO Schema, ZIO Streams et zio-json. Le stockage durable utilise PostgreSQL 18, JDBC, HikariCP et Flyway. Les tests utilisent ZIO Test et Testcontainers. sbt compile le projet ; sbt-assembly produit le JAR utilisé dans Docker Compose.

## Installation et lancement

Prérequis : Git et Docker avec le plugin Compose pour le lancement complet du backend. Le mode mémoire hors Docker demande un JDK 21 ou plus récent et le lanceur sbt. Les exemples utilisent un shell compatible POSIX et `curl` ; l'exemple d'écriture utilise aussi `jq`.

Remplacez `URL_DU_DEPOT` par l'adresse du dépôt auquel vous avez accès. Aucune clé API ni création de base préalable n'est nécessaire.

```bash
git clone URL_DU_DEPOT TokenScope
cd TokenScope
```

### Configuration pour un essai isolé (facultatif)

Utilisez ces réglages si le port 8080 est occupé ou si vous voulez essayer l'application sans monter de journaux personnels. Les deux dossiers de sessions sont vides.

```bash
export BACKEND_PORT=18080
SESSIONS_DIR="$(mktemp -d /tmp/tokenscope-sessions.XXXXXX)"
export COMPOSE_PROJECT_NAME="$(basename "$SESSIONS_DIR" | tr '[:upper:].' '[:lower:]-')"
export HOST_CLAUDE_DIR="$SESSIONS_DIR/claude"
export HOST_CODEX_DIR="$SESSIONS_DIR/codex"
mkdir -p "$HOST_CLAUDE_DIR/projects" "$HOST_CODEX_DIR/sessions"
```

### Avec Docker Compose

Depuis la racine :

```bash
docker compose up --build -d --wait
BASE_URL="http://127.0.0.1:${BACKEND_PORT:-8080}"
curl -fsS "$BASE_URL/health/ready"
```

La réponse attendue est `{"status":"UP","storage":"postgres"}`. Flyway applique les migrations avant l'ouverture de l'API. PostgreSQL n'a aucun port publié ; seul le port HTTP du backend est accessible sur l'interface locale de l'hôte.

### Sans Docker, en mémoire

Depuis la racine :

```bash
cd backend
STORAGE=memory sbt run
```

L'API répond sur `127.0.0.1:8080` et `/health/ready` indique `memory`. Si nécessaire, choisissez un autre port : `SERVER_PORT=18080 STORAGE=memory sbt run`. Les exemples de requêtes ci-dessous utilisent `BASE_URL` : définissez-le sur l'URL de ce serveur si vous utilisez sbt.

### Configuration et stockage

Les valeurs par défaut suffisent pour démarrer. Copiez [le fichier d'exemple](.env.example) en `.env` si vous voulez modifier les réglages de Compose. Pour sbt, passez les variables dans l'environnement du processus ; sbt ne lit pas ce fichier automatiquement. Les variables de connexion, du pool et de CORS sont détaillées dans [le README du backend](backend/README.md#variables-denvironnement).

- **PostgreSQL** : persiste l'historique dans le volume nommé `tokenscope-data` de votre projet Compose. Un arrêt ou un redémarrage ordinaire conserve la base. L'option `docker compose down -v` supprime le volume et ses données.
- **Mémoire** : utilise le même contrat de stockage. Le mode ne requiert ni Docker ni base et perd ses données à l'arrêt. Il convient à un essai ou à l'exécution des tests unitaires.

### Données de démonstration

Depuis la racine, chargez la démo, puis consultez les statistiques filtrées :

```bash
./scripts/seed-demo.sh
curl -fsS "$BASE_URL/api/v1/stats?source=DEMO"
```

Le premier chargement sur une base vide ajoute 480 consommations sur 30 jours. Le second en ajoute zéro. Si seul `.env` définit un port différent, passez-le aussi au script (par exemple `BACKEND_PORT=18080 ./scripts/seed-demo.sh`). Pour filtrer l'historique, les statistiques ou l'export, utilisez `source=DEMO`.

### Import des sessions locales

```bash
curl -fsS -X POST "$BASE_URL/api/v1/imports/local"
curl -fsS "$BASE_URL/api/v1/imports/local/status"
```

Le backend lit les journaux Claude Code sous `~/.claude/projects` et les fichiers `rollout-*.jsonl` de Codex sous `~/.codex/sessions`. Il n'extrait que les métadonnées nécessaires : compteurs, modèle, date et dossier de travail. Les prompts, réponses et fichiers d'authentification ne sont ni extraits ni stockés. Compose monte uniquement les deux sous-dossiers de sessions, en lecture seule. Configurez `HOST_CLAUDE_DIR` et `HOST_CODEX_DIR` pour changer les dossiers hôte, ou `CLAUDE_HOME` et `CODEX_HOME` hors Docker. Un dossier source absent n'empêche pas l'autre import.

`IMPORT_INTERVAL` est vide par défaut. Par exemple, `5m` lance un import au démarrage puis toutes les cinq minutes après la fin de la tentative précédente. L'import manuel reste possible hors d'une exécution en cours. Les modèles absents du catalogue sont créés sans tarif ; renseignez leurs prix pour calculer le coût des futures consommations.

### Utiliser l'API

`$BASE_URL/docs` affiche Swagger UI et `$BASE_URL/openapi.json` fournit le contrat généré. Les ressources métier sont sous `/api/v1`. Les montants JSON sont des chaînes décimales ; les valeurs inconnues sont `null`. Les filtres temporels utilisent un début inclus et une fin exclue. Les erreurs métier utilisent la forme `{"error":{"code":"…","message":"…","details":{}}}`.

Exemples de lecture et d'export :

```bash
curl -fsS "$BASE_URL/api/v1/providers"
curl -fsS "$BASE_URL/api/v1/requests?limit=5&sort=occurredAt&order=desc"
curl -fsS "$BASE_URL/api/v1/stats/top?metric=totalCost&n=3&source=DEMO"
curl -fsS "$BASE_URL/api/v1/requests/export/csv?source=DEMO" -o consommations.csv
```

Exemple d'écriture : créez un projet, puis enregistrez une consommation pour un modèle du catalogue. Exécutez ce bloc sur un projet neuf, ou changez le nom si le slug existe déjà.

```bash
PROJECT_ID=$(curl -fsS -X POST "$BASE_URL/api/v1/projects" \
  -H 'Content-Type: application/json' \
  -d '{"name":"Essai API"}' | jq -er .id)

jq -n --arg id "$PROJECT_ID" --arg at "$(date -u '+%Y-%m-%dT%H:%M:%SZ')" \
  '{projectId:$id,provider:"anthropic",model:"claude-opus-5-5",inputTokens:1000,outputTokens:500,status:"SUCCESS",source:"EXTERNAL",occurredAt:$at}' |
  curl -fsS -X POST "$BASE_URL/api/v1/requests" \
    -H 'Content-Type: application/json' --data-binary @-
```

La réponse inclut l'identifiant, `version: 1` et `"costUsd":"0.014000000000"` avec les tarifs initiaux. Pour modifier ou supprimer cette ligne, envoyez la dernière version lue via `expectedVersion`.

### Arrêter Compose

```bash
docker compose down
```

## Vérifications du backend

Depuis la racine. Gardez Docker démarré pour `it/test` : Testcontainers crée sa propre base, isolée de celle de Compose.

```bash
cd backend
sbt -batch clean compile test scalafmtCheckAll scalafmtSbtCheck it/scalafmtCheckAll
sbt -batch it/test
```

## Programmation fonctionnelle

La [validation des consommations](backend/src/main/scala/tokenscope/domain/validation/RequestValidation.scala) renvoie un `Either` ; l'[usage](backend/src/main/scala/tokenscope/domain/model/AIRequest.scala) et les tarifs facultatifs utilisent `Option`. Le [calcul de coût](backend/src/main/scala/tokenscope/domain/pricing/CostCalculator.scala) ne dépend que des compteurs et du tarif passés en paramètres ; il arrondit une seule fois à 12 décimales. Le [résumé statistique](backend/src/main/scala/tokenscope/domain/analytics/StatsCalculator.scala) parcourt un instantané immuable avec `foldLeft`. Les parseurs [Claude Code](backend/src/main/scala/tokenscope/domain/ingest/ClaudeCodeLogParser.scala) et [Codex](backend/src/main/scala/tokenscope/domain/ingest/CodexLogParser.scala) ne dépendent ni du système de fichiers ni du stockage.

Les effets restent explicites : le [service des consommations](backend/src/main/scala/tokenscope/application/service/RequestService.scala) compose des effets ZIO, tandis qu'[AppLayers](backend/src/main/scala/tokenscope/AppLayers.scala) injecte l'implémentation de stockage. Les appels JDBC sont exécutés hors du pool de calcul, dans les [transactions de Database](backend/src/main/scala/tokenscope/infrastructure/persistence/postgres/Database.scala).

## Concurrence et intégrité

Deux insertions ne doivent ni se perdre ni créer un doublon. En mémoire, [le repository](backend/src/main/scala/tokenscope/infrastructure/persistence/memory/InMemoryAIRequestRepository.scala) vérifie puis écrit dans un même `Ref.modify` sur l'état immuable. PostgreSQL garantit les clés et contraintes dans [la migration V1](backend/src/main/resources/db/migration/V1__create_tables.sql) et conditionne les écritures à la version dans [le repository JDBC](backend/src/main/scala/tokenscope/infrastructure/persistence/postgres/PostgresAIRequestRepository.scala). Si deux clients modifient la version 1, un seul obtient la version 2 ; l'autre reçoit un conflit `409`. Les statistiques utilisent un seul instantané borné. À l'import, [un sémaphore](backend/src/main/scala/tokenscope/application/service/ImportService.scala) refuse une seconde exécution et les identifiants déterministes évitent les doublons à la relecture.

| Tests PRD | Ce qu'ils vérifient | Fichier |
|---|---|---|
| A, C, D, F en mémoire | 1 000 insertions ; doublon ; mises à jour concurrentes à version égale ; suppression contre modification | [RequestConcurrencySpec](backend/src/test/scala/tokenscope/infrastructure/persistence/memory/RequestConcurrencySpec.scala) |
| B, C, D, F sur PostgreSQL | Les mêmes invariants avec de vraies transactions et un parallélisme borné pour B | [PostgresConcurrency](backend/integration-tests/src/test/scala/tokenscope/infrastructure/persistence/postgres/PostgresConcurrency.scala) |
| E | Cohérence des agrégats pendant les insertions | [StatsServiceSpec](backend/src/test/scala/tokenscope/application/service/StatsServiceSpec.scala) |
| G, H sur les deux stockages | Refus d'un deuxième import simultané et même projet pour 50 appels concurrents sur un chemin | [Contrat d'import](backend/src/test/scala/tokenscope/application/ingest/ImportServiceContract.scala), [contrat des repositories](backend/src/test/scala/tokenscope/application/repository/ImportRepositoryContract.scala) |

## Limites et suites

- Un rapport statistique ou un export est limité à 100 000 consommations correspondantes. Au-delà, réduisez les filtres.
- Le coût est une estimation en USD. Les paliers de contexte et les différentes durées de cache ne sont pas modélisés. Les tarifs du catalogue ne sont pas synchronisés automatiquement.
- PostgreSQL stocke les instants à la microseconde. Le coût stocké est en `NUMERIC(35,12)`, plutôt que `NUMERIC(30,12)` dans la [spécification initiale](docs/PRD.md#94-table-ai_requests), pour couvrir tous les coûts calculables du domaine.
- L'état de l'import disparaît au redémarrage. Les fichiers sont relus à la synchronisation suivante ; les consommations déjà présentes ne sont pas réinsérées. Les journaux sont des formats internes aux outils et peuvent évoluer.
- Le frontend React (tableau de bord, historique, projets, réglages, état de l'import et captures) n'est pas encore implémenté. Le Playground, OpenCode et OpenTelemetry sont des pistes d'évolution. L'API est destinée à la machine locale et ne fournit pas d'authentification.
