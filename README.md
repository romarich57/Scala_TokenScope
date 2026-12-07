# TokenScope

**Suivez votre consommation de tokens IA et son coût estimé, sur votre machine.**

Les outils d'IA ne comptent pas tous les tokens de la même façon, et leurs historiques sont dispersés. TokenScope regroupe les consommations par projet, fournisseur et modèle. Il distingue les tokens d'entrée hors cache, de sortie, lus en cache et écrits en cache. Une quantité ou un tarif inconnu reste indisponible ; un coût nul signifie que les données connues aboutissent effectivement à zéro.

Projet universitaire de programmation fonctionnelle en Scala développé dans le cadre d'IG5. **Évaluateur : commencer par le [guide d'évaluation](GUIDE_ENSEIGNANT.md)** (site déployé, tests rapides, contributeurs : [CONTRIBUTORS.md](CONTRIBUTORS.md)).

## Fonctionnalités disponibles

- Créer et consulter les projets, lister les fournisseurs, ajouter des modèles et modifier leurs tarifs.
- Enregistrer, consulter, modifier et supprimer des consommations ; filtrer, trier et paginer l'historique.
- Calculer les coûts en USD et conserver le tarif utilisé pour chaque consommation. Pour un abonnement, il s'agit d'un équivalent au tarif API, pas du montant facturé.
- Produire des statistiques, des séries quotidiennes UTC, des classements Top N et un export CSV.
- Importer les métadonnées des sessions locales Claude Code et Codex, à la demande ou périodiquement.
- Charger un jeu de démonstration facultatif dont les consommations portent la source `DEMO`. Le rechargement ne crée pas de doublon.

L'interface web (React) présente un tableau de bord filtrable (indicateurs, répartition des quatre catégories de tokens, séries quotidiennes, répartitions, Top N, activité récente), l'historique des consommations avec création, modification et suppression, les projets et les réglages (modèles, tarifs, import local). Elle n'effectue aucun calcul : coûts et statistiques viennent du backend. Swagger UI permet aussi d'essayer l'API directement.

## Architecture et technologies

Le module `api` traduit le contrat HTTP. `application` orchestre les opérations et définit les contrats de stockage ; `domain` contient le métier pur. `infrastructure` implémente la persistance et la lecture locale. [L'architecture détaillée](docs/architecture.md) explique l'organisation du dépôt.

Le frontend utilise React, TypeScript, Vite, Tailwind CSS, Recharts, React Router et TanStack Query ; seul son dossier `data/` appelle l'API. Le backend utilise Scala 3, ZIO 2, ZIO HTTP, ZIO Schema, ZIO Streams et zio-json. Le stockage durable utilise PostgreSQL 18, JDBC, HikariCP et Flyway. Les tests utilisent ZIO Test et Testcontainers. sbt compile le projet ; sbt-assembly produit le JAR utilisé dans Docker Compose.

## Installation et lancement

Prérequis : Git et Docker avec le plugin Compose pour le lancement complet. Le mode mémoire hors Docker demande un JDK 21 ou plus récent et le lanceur sbt ; le frontend hors Docker demande Node.js 22 ou plus récent. Les exemples utilisent un shell compatible POSIX et `curl` ; l'exemple d'écriture utilise aussi `jq`.

Aucune clé API ni création de base préalable n'est nécessaire.

```bash
git clone https://github.com/romarich57/Scala_TokenScope.git TokenScope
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

La réponse attendue est `{"status":"UP","storage":"postgres"}`. Flyway applique les migrations avant l'ouverture de l'API. PostgreSQL n'a aucun port publié ; seuls les ports HTTP du backend et de l'interface sont accessibles sur l'interface locale de l'hôte.

L'interface web est alors disponible sur <http://localhost:3000> (port `FRONTEND_PORT`). Son serveur relaie `/api` vers le backend.

### Sans Docker, en mémoire

Depuis la racine :

```bash
cd backend
STORAGE=memory sbt run
```

L'API répond sur `127.0.0.1:8080` et `/health/ready` indique `memory`. Si nécessaire, choisissez un autre port : `SERVER_PORT=18080 STORAGE=memory sbt run`. Les exemples de requêtes ci-dessous utilisent `BASE_URL` : définissez-le sur l'URL de ce serveur si vous utilisez sbt.

### Interface web en développement

Avec un backend démarré par l'une des méthodes précédentes, depuis la racine :

```bash
cd frontend
npm ci
npm run dev
```

L'interface répond sur <http://localhost:5173> et relaie `/api` vers `http://localhost:8080`. Si le backend utilise un autre port : `BACKEND_URL=http://localhost:18080 npm run dev`. Le [README du frontend](frontend/README.md) détaille l'organisation du code.

### Configuration et stockage

Les valeurs par défaut suffisent pour démarrer. Copiez [le fichier d'exemple](.env.example) en `.env` si vous voulez modifier les réglages de Compose. Pour sbt, passez les variables dans l'environnement du processus ; sbt ne lit pas ce fichier automatiquement. Les variables de connexion, du pool et de CORS sont détaillées dans [le README du backend](backend/README.md#variables-denvironnement).

- **PostgreSQL** : persiste l'historique dans le volume nommé `tokenscope-data` de votre projet Compose. Un arrêt ou un redémarrage ordinaire conserve la base. L'option `docker compose down -v` supprime le volume et ses données.
- **Mémoire** : utilise le même contrat de stockage. Le mode ne requiert ni Docker ni base et perd ses données à l'arrêt. Il convient à un essai ou à l'exécution des tests unitaires.

### Comptes et session

Chaque utilisateur a un compte (identifiant et mot de passe) et ne voit que ses propres projets, consommations et statistiques. Le catalogue des fournisseurs, des modèles et des tarifs est commun. L'interface web affiche une page de connexion qui permet aussi de créer un compte. La page Settings affiche le jeton de télémétrie personnel du compte.

La sécurité est volontairement simple : les mots de passe sont comparés tels quels, sans hachage, et les sessions sont gardées en mémoire par le backend, si bien qu'un redémarrage déconnecte tout le monde. Réservez cette application à un usage local ou à un réseau de confiance.

Toutes les routes `/api/v1`, sauf `auth/register` et `auth/login`, exigent le cookie de session `tokenscope_session` (sinon 401). Avec curl, ouvrez une session dans un fichier de cookies, puis passez-le aux requêtes suivantes :

```bash
COOKIES="$(mktemp)"
CREDENTIALS='{"username":"moi","password":"mon-mot-de-passe"}'
curl -fsS -H 'Content-Type: application/json' -d "$CREDENTIALS" "$BASE_URL/api/v1/auth/register"
curl -fsS -c "$COOKIES" -H 'Content-Type: application/json' -d "$CREDENTIALS" "$BASE_URL/api/v1/auth/login"
curl -fsS -b "$COOKIES" "$BASE_URL/api/v1/auth/me"
```

Les exemples suivants réutilisent `$COOKIES`. Les données présentes avant l'ajout des comptes (migration V3) appartiennent au compte interne `system`, qui ne peut pas se connecter : elles ne sont donc plus visibles.

### Données de démonstration

Depuis la racine, chargez la démo dans un compte existant, puis consultez les statistiques filtrées :

```bash
TOKENSCOPE_USERNAME=moi TOKENSCOPE_PASSWORD=mon-mot-de-passe ./scripts/seed-demo.sh
curl -fsS -b "$COOKIES" "$BASE_URL/api/v1/stats?source=DEMO"
```

Le premier chargement dans un compte ajoute 480 consommations sur 30 jours. Le second en ajoute zéro. Si seul `.env` définit un port différent, passez-le aussi au script (par exemple `BACKEND_PORT=18080 ./scripts/seed-demo.sh`). Pour filtrer l'historique, les statistiques ou l'export, utilisez `source=DEMO`.

### Import des sessions locales

```bash
curl -fsS -b "$COOKIES" -X POST "$BASE_URL/api/v1/imports/local"
curl -fsS -b "$COOKIES" "$BASE_URL/api/v1/imports/local/status"
```

Le backend lit les journaux Claude Code sous `~/.claude/projects` et les fichiers `rollout-*.jsonl` de Codex sous `~/.codex/sessions`. Il n'extrait que les métadonnées nécessaires : compteurs, modèle, date et dossier de travail. Les prompts, réponses et fichiers d'authentification ne sont ni extraits ni stockés. Compose monte uniquement les deux sous-dossiers de sessions, en lecture seule. Configurez `HOST_CLAUDE_DIR` et `HOST_CODEX_DIR` pour changer les dossiers hôte, ou `CLAUDE_HOME` et `CODEX_HOME` hors Docker. Un dossier source absent n'empêche pas l'autre import. Un fichier illisible n'interrompt pas l'import : il est relu à l'import suivant.

L'import enregistre les sessions dans le compte de l'utilisateur qui le lance. Deux utilisateurs qui importent les mêmes fichiers obtiennent chacun leur copie.

`IMPORT_INTERVAL` est vide par défaut. Par exemple, `5m` lance un import au démarrage puis toutes les cinq minutes après la fin de la tentative précédente. Cet import périodique n'est rattaché à aucun utilisateur : il enregistre dans le compte interne `system`, invisible dans l'interface. Avec les comptes, préférez le bouton **Sync local sessions**. L'import manuel reste possible hors d'une exécution en cours. Les modèles absents du catalogue sont créés sans tarif ; renseignez leurs prix pour calculer le coût des futures consommations.

### Utiliser l'API

`$BASE_URL/docs` affiche Swagger UI et `$BASE_URL/openapi.json` fournit le contrat généré. Les ressources métier sont sous `/api/v1`. Les montants JSON sont des chaînes décimales ; les valeurs inconnues sont `null`. Les filtres temporels utilisent un début inclus et une fin exclue. Les erreurs métier utilisent la forme `{"error":{"code":"…","message":"…","details":{}}}`.

Exemples de lecture et d'export :

```bash
curl -fsS -b "$COOKIES" "$BASE_URL/api/v1/providers"
curl -fsS -b "$COOKIES" "$BASE_URL/api/v1/requests?limit=5&sort=occurredAt&order=desc"
curl -fsS -b "$COOKIES" "$BASE_URL/api/v1/stats/top?metric=totalCost&n=3&source=DEMO"
curl -fsS -b "$COOKIES" "$BASE_URL/api/v1/requests/export/csv?source=DEMO" -o consommations.csv
```

Exemple d'écriture : créez un projet, puis enregistrez une consommation pour un modèle du catalogue. Exécutez ce bloc sur un projet neuf, ou changez le nom si le slug existe déjà.

```bash
PROJECT_ID=$(curl -fsS -b "$COOKIES" -X POST "$BASE_URL/api/v1/projects" \
  -H 'Content-Type: application/json' \
  -d '{"name":"Essai API"}' | jq -er .id)

jq -n --arg id "$PROJECT_ID" --arg at "$(date -u '+%Y-%m-%dT%H:%M:%SZ')" \
  '{projectId:$id,provider:"anthropic",model:"claude-opus-5-5",inputTokens:1000,outputTokens:500,status:"SUCCESS",source:"EXTERNAL",occurredAt:$at}' |
  curl -fsS -b "$COOKIES" -X POST "$BASE_URL/api/v1/requests" \
    -H 'Content-Type: application/json' --data-binary @-
```

La réponse inclut l'identifiant, `version: 1` et `"costUsd":"0.014000000000"` avec les tarifs initiaux. Les compteurs sont regroupés dans `usage` et les tarifs appliqués dans `pricing` ; chacun vaut `null` lorsqu'il est inconnu. Pour modifier ou supprimer cette ligne, envoyez la dernière version lue via `expectedVersion`.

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

Plusieurs clients HTTP, l'import manuel et l'import périodique peuvent écrire en même temps. Si deux écritures lisent le même état puis enregistrent chacune leur résultat, la seconde efface la première (mise à jour perdue) ; deux insertions du même identifiant pourraient aussi créer un doublon. Chaque opération qui vérifie puis écrit est donc atomique.

**En mémoire.** L'état est une valeur immuable placée dans un `Ref`. [`Ref.modify`](backend/src/main/scala/tokenscope/infrastructure/persistence/memory/StoreWrites.scala) lit l'état courant, calcule la transition, puis publie le nouvel état par compare-and-set : si une autre fibre a publié entre-temps, la transition est recalculée sur l'état le plus récent. La vérification (doublon, version) et l'écriture forment ainsi une seule opération, sans verrou. Un `get` suivi d'un `set` laisserait deux fibres partir du même état, et le second `set` effacerait le premier. Comme la transition peut être rejouée, c'est une fonction pure : ni horloge, ni journalisation, ni valeur aléatoire à l'intérieur.

**Sur PostgreSQL.** La base garantit les invariants, même entre plusieurs processus :

- les clés primaires et les contraintes d'unicité de [la migration V1](backend/src/main/resources/db/migration/V1__create_tables.sql) (identifiant, slug, chemin local, couple fournisseur et modèle) refusent un doublon ; l'erreur devient un `409` ;
- verrouillage optimiste : chaque consommation porte une `version`. [La modification](backend/src/main/scala/tokenscope/infrastructure/persistence/postgres/PostgresAIRequestRepository.scala) est une seule requête `UPDATE … SET version = version + 1 WHERE id = ? AND version = ?`. Une seconde transaction sur la même ligne attend le verrou de ligne, puis PostgreSQL réévalue la condition sur la ligne validée : la version a changé, aucune ligne n'est modifiée et le client reçoit `409 VERSION_CONFLICT`. La suppression suit la même règle. Aucun verrou n'est conservé entre la lecture et l'écriture du client ;
- la découverte d'un projet ou d'un modèle à l'import utilise `INSERT … ON CONFLICT DO NOTHING`, puis relit la ligne gagnante : 50 imports simultanés du même dossier créent un seul projet (test H) ;
- une page de la liste et son total viennent de la même requête (`count(*) OVER ()`). Les statistiques et l'export sont calculés sur le résultat d'une seule requête, borné à 100 000 lignes.

**À l'import.** [Un sémaphore à un permis](backend/src/main/scala/tokenscope/application/service/ImportService.scala) n'autorise qu'un import à la fois. `tryWithPermit` refuse immédiatement un second import (`409 IMPORT_ALREADY_RUNNING`) au lieu de le mettre en attente ; l'import périodique passe alors son tour. Les fichiers sont analysés en parallèle, quatre au plus, avec `foreachPar`. Chaque consommation importée reçoit un UUID v5 calculé à partir d'une clé stable de son entrée de journal : relire un fichier ne réinsère rien.

**Pourquoi deux stockages.** PostgreSQL est le stockage par défaut : les données sont durables et les contraintes sont vérifiées par la base dans des transactions. Le mode mémoire (`STORAGE=memory`) démarre sans Docker ni base, pour un essai rapide ; ses données disparaissent à l'arrêt et il ne sert qu'un seul processus. Les deux implémentations passent les mêmes suites de contrat ([consommations](backend/src/test/scala/tokenscope/application/repository/AIRequestRepositoryContract.scala), [catalogue et projets](backend/src/test/scala/tokenscope/application/repository/CatalogRepositoryContract.scala), [import](backend/src/test/scala/tokenscope/application/repository/ImportRepositoryContract.scala)) : l'API se comporte de la même façon avec l'un ou l'autre.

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
- Le frontend n'a pas de tests automatisés : il est vérifié par le type-check, le lint et les parcours manuels du PRD §17.6. Les captures d'écran restent à ajouter. Le Playground, OpenCode et OpenTelemetry sont des pistes d'évolution. L'API est destinée à la machine locale et ne fournit pas d'authentification.

## Télémétrie

Claude Code et Codex peuvent envoyer leurs consommations en temps réel. Démarrez le Collector avec `docker compose --profile telemetry up --build -d --wait`, activez la télémétrie dans Settings, puis copiez dans votre shell (Claude Code) ou dans `~/.codex/config.toml` (Codex) les réglages affichés, qui contiennent votre jeton personnel. Les consommations reçues vont dans votre compte uniquement. La télémétrie et l'import local enregistrent les mêmes appels sous des sources distinctes (« Claude Code (telemetry) » et « Claude Code (local import) ») : utiliser un seul canal par outil. L'import local crée un projet par dossier de travail ; la télémétrie, qui ne transmet pas le dossier, range tout dans « Telemetry » sauf si un projet est choisi dans Settings. Tableau comparatif, parcours de test, fonctionnement et limites : [docs/telemetry.md](docs/telemetry.md).

## Instance en ligne

Une instance est déployée sur <https://tokenscope.romdev.cloud>. Créez un compte, activez la télémétrie dans Settings, puis copiez les réglages affichés dans le shell où vous lancez Claude Code (ou dans `~/.codex/config.toml`) : les consommations s'affichent sur le Dashboard quelques secondes après chaque requête. Swagger y est disponible sur `/docs`. L'import local n'y est pas actif : le serveur n'a pas accès aux journaux de votre poste. Installation et mise à jour : [docs/deployment.md](docs/deployment.md).
