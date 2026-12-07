# Télémétrie locale — état de développement

Cette branche contient une intégration partielle, pas une fonctionnalité validée de bout en bout.

## Architecture et configuration

Le Collector Contrib 0.123.0 reçoit OTLP gRPC (4317) ou HTTP (4318), filtre les seuls logs
Claude `claude_code.api_request` et Codex `codex.sse_event` / `response.completed`, supprime
le corps et les attributs hors liste autorisée, puis exporte en OTLP/JSON vers le backend.
Les métriques ne sont jamais transformées en consommations individuelles.

Définir un secret aléatoire `TELEMETRY_TOKEN` dans l'environnement du backend et du Collector.
Puis lancer `docker compose --profile telemetry up --build -d --wait`.
Les ports OTLP sont publiés uniquement sur 127.0.0.1. Le profil est facultatif.
Le backend n'accepte les changements de réglage et les lots qu'avec le bearer secret.
Saisir ce secret dans Settings pour changer le récepteur ; il n'est pas conservé dans localStorage.
Le réglage est désactivé initialement et durable en PostgreSQL via V3. Le stockage mémoire reste
volatil, y compris pour ce réglage.

## Claude Code

Avant une nouvelle session, définir :

```sh
export CLAUDE_CODE_ENABLE_TELEMETRY=1
export OTEL_LOGS_EXPORTER=otlp
export OTEL_EXPORTER_OTLP_PROTOCOL=http/protobuf
export OTEL_EXPORTER_OTLP_ENDPOINT=http://127.0.0.1:4318
export OTEL_RESOURCE_ATTRIBUTES=tokenscope.project_id=UUID_D_UN_PROJET_EXISTANT
```

Ne pas activer les options d'export des prompts, réponses ou détails d'outils.
Le modèle inconnu est créé avec tarifs inconnus ; le coût est alors indisponible jusqu'à
configuration du catalogue pour les futures consommations. Le coût provient de CostCalculator.
Les quatre compteurs doivent être explicitement présents ; un cache absent est rejeté.

## Codex — blocage de couverture

La configuration utilisateur utilise `[otel]` dans `~/.codex/config.toml` :

```toml
[otel]
log_user_prompt = false
exporter = { otlp-http = { endpoint = "http://127.0.0.1:4318/v1/logs", protocol = "binary" } }
```

La réception exige aussi `tokenscope.project_id` et un ID natif request_id, response_id ou
client_request_id sur chaque complétion. Leur présence n'est pas garantie par les versions
Codex examinées. Aucune configuration automatique n'est livrée pour injecter artificiellement
ces identifiants. Les événements sans ces métadonnées sont rejetés : la collecte automatique
Codex complète n'est donc pas livrée. Une validation sur versions réelles est nécessaire.
Le normaliseur traite input_token_count comme incluant cached_token_count et cache_write_token_count.
Cette sémantique devra être confirmée pour chaque version supportée.

## Intégrité et confidentialité

L'identité intra-OTLP repose sur outil + session + ID natif et produit un UUID v5 stable.
La clé primaire et `insertAllIgnoringDuplicates` assurent l'insertion atomique en concurrence.
Le préfixe telemetry distingue ces UUID des imports JSONL. Les imports restent inchangés.
Aucun rapprochement approximatif n'est effectué. Une même requête peut donc être enregistrée
par télémétrie ET JSONL : la déduplication inter-canaux n'est pas résolue.
Le modèle et le projet restent obligatoires ; un projet inconnu est rejeté, jamais inventé.
Les endpoints de statut exposent uniquement les dernières réceptions acceptées, en mémoire,
pas une preuve de configuration des CLI. Les configurations utilisateur ne sont jamais écrites.
Le Collector reçoit les logs source avant filtrage : désactiver les options sensibles à la source
reste nécessaire. Aucun exporter de debug ni stockage de payload brut n'est configuré.

## HTTP et SSE

- GET /api/v1/telemetry/status
- PUT /api/v1/telemetry/settings : bearer requis, corps {"enabled":true}
- POST /api/v1/telemetry/v1/logs : bearer requis, OTLP/JSON depuis le Collector
- GET /api/v1/telemetry/events : notifications SSE sans données de consommation

La limite de corps existante (1 Mio) s'applique. Le Collector transmet des lots limités à 100 logs.
Le bus de notification est borné (64 éléments, sliding). Les abonnements sont scoped et limités
à 32, avec heartbeat toutes les 15 secondes. Le navigateur invalide usage et catalogue à la
connexion/reconnexion et à chaque changement. Nginx désactive le buffering. Aucun replay durable :
REST restaure l'état. Si SSE est indisponible, le Dashboard invalide ses données toutes les 30 secondes. Les notifications concernent les insertions télémétriques ; les imports et
mutations existants conservent leurs mécanismes actuels de rafraîchissement.
L'arrêt du Collector ou du backend peut perdre des événements : les files sont volatiles et les
retries bornés. SSE indique la connexion aux notifications, pas que les CLI sont connectés.

## Vérifications restantes

Valider codecs et API sur ZIO HTTP 3.12.0, les contrats mémoire/PostgreSQL, les migrations,
les transitions concurrentes ON/OFF, la déconnexion SSE, le rendu et le chemin complet avec
les deux CLI. Les tests ajoutés couvrent les parseurs Claude/Codex, les réglages protégés, les retransmissions
concurrentes en mémoire et le cycle de vie EventSource. Des tests de rendu React et de SSE multiclient
restent nécessaires.
Le Collector dispose de l'extension health_check interne (13133) et d'un healthcheck Docker.
La branche ne doit pas être fusionnée avant résolution des limites listées dans le rapport ci-dessous.

## Références officielles

- https://code.claude.com/docs/en/monitoring-usage
- https://github.com/openai/codex/tree/main/codex-rs/otel
- https://github.com/openai/codex/blob/rust-v0.153.4/codex-rs/otel/src/events/session_telemetry.rs
- https://opentelemetry.io/docs/specs/otlp/
- https://github.com/open-telemetry/opentelemetry-collector/tree/main/exporter/otlphttpexporter

Version CLI détectée : codex-cli 0.167.0-alpha.3.2. Son lancement réel a été vérifié avec un
fournisseur Responses local factice ; aucun appel de modèle externe n'a été effectué et aucune
conversation n'a été conservée. L'export observé contient des événements sans usage et un événement
avec compteurs, horodatage, conversation.id, modèle et slug, mais pas d'identifiant natif de requête.
Le fixture versionné contient uniquement les métadonnées autorisées. Claude Code est absent du PATH.

## Rapport de livraison (6 décembre 2026)

### 1. Résultat

Implémentation partielle intégrée au projet, compilée et testée. La mission complète n'est pas
achevée : les CLI réels et leur corrélation doivent encore être validés, et plusieurs exigences
restent à terminer. Ne pas fusionner cette branche en l'état.

### 2. Architecture finale de cette branche

Collector OTLP → métadonnées OTLP/JSON → normaliseur pur → TelemetryService → repositories
existants → notifications Hub/SSE → invalidation TanStack Query. PostgreSQL et mémoire utilisent
la même orchestration et les mêmes modèles métier. Aucun calcul financier dans React.

### 3. Fichiers créés

- `backend/otel-collector.yaml`
- `backend/src/main/resources/db/migration/V3__telemetry_settings.sql`
- `backend/src/main/scala/tokenscope/api/TelemetryEndpoints.scala`
- `backend/src/main/scala/tokenscope/application/repository/TelemetrySettingsRepository.scala`
- `backend/src/main/scala/tokenscope/application/service/TelemetryService.scala`
- `backend/src/main/scala/tokenscope/domain/ingest/TelemetryParser.scala`
- `backend/src/main/scala/tokenscope/infrastructure/persistence/memory/MemoryTelemetrySettings.scala`
- `backend/src/main/scala/tokenscope/infrastructure/persistence/postgres/PostgresTelemetrySettings.scala`
- `backend/src/test/scala/tokenscope/api/TelemetryEndpointsSpec.scala`
- `backend/src/test/scala/tokenscope/domain/ingest/TelemetryParserSpec.scala`
- `docs/telemetry.md`
- `frontend/src/data/telemetry.ts`
- `frontend/src/data/telemetryStream.test.mjs`
- `frontend/src/data/telemetryStream.ts`
- `frontend/src/features/dashboard/LiveIndicator.tsx`
- `frontend/src/features/settings/TelemetryPanel.tsx`

### 4. Fichiers modifiés

- `.env.example`
- `AGENTS.md`
- `README.md`
- `backend/README.md`
- `backend/integration-tests/src/test/scala/tokenscope/infrastructure/persistence/postgres/PostgresSchemaSpec.scala`
- `backend/src/main/scala/tokenscope/AppLayers.scala`
- `backend/src/main/scala/tokenscope/Main.scala`
- `backend/src/main/scala/tokenscope/api/ApiRoutes.scala`
- `backend/src/main/scala/tokenscope/infrastructure/config/AppConfig.scala`
- `docker-compose.yml`
- `docs/architecture.md`
- `frontend/README.md`
- `frontend/nginx.conf`
- `frontend/package.json`
- `frontend/src/features/dashboard/DashboardPage.tsx`
- `frontend/src/features/settings/SettingsPage.tsx`

### 5. Dépendances

Aucune dépendance applicative ajoutée. Collector Contrib 0.123.0 en conteneur, pour gérer
HTTP/gRPC et Protobuf sans récepteur Protobuf complet dans l'application. Le test frontend
utilise node:test et le compilateur TypeScript déjà présent.

### 6. Migration

V3__telemetry_settings.sql ajoute une préférence de réception unique, désactivée initialement.
Aucune migration préexistante modifiée. Application et reconstruction vérifiées sur PostgreSQL 18.

### 7. Endpoints

Les quatre routes sont décrites plus haut. Les contrats Endpoint typés correspondants alimentent
la documentation OpenAPI générée ; les handlers restent des routes ZIO HTTP explicites.

### 8. ON/OFF

Bearer nécessaire pour modifier le réglage. Le sémaphore attend la fin des écritures avant
la désactivation. Historique conservé. Persistance du réglage en PostgreSQL seulement.

### 9. SSE

Hub sliding borné, 32 abonnements maximum, heartbeats, abonnement scoped, invalidation REST
à la reconnexion, et polling de repli toutes les 30 secondes si SSE est indisponible.
Pas de replay durable et pas de notification sur les écritures hors télémétrie.

### 10. Déduplication

UUID v5 basé sur un identifiant natif et la session ; clé primaire atomique côté stockage.
Pas de fusion heuristique et pas de garantie inter-canaux. Les événements sans identité native
vérifiable sont rejetés, ce qui bloque une couverture universelle des versions Codex.

### 11. Validations exécutées

- Backend via le lanceur sbt 1.13.1 (sbt absent du PATH) : compilation et 123 tests réussis lors
  de la dernière exécution complète. Une nouvelle exécution est en cours pour ce rapport.
- it/test : 24 tests passent sur PostgreSQL 18.7 Testcontainers, dont les migrations et le réglage.
- scalafmtAll, scalafmtSbt, it/scalafmtAll, puis tous leurs contrôles : réussis.
- Frontend : npm run lint, vérification TypeScript, npm run build et tests node:test/JSDOM : réussis
  lors de la dernière exécution. Une nouvelle vérification est en cours pour ce rapport.
- Avertissement Vite conservé : bundle principal supérieur à 500 kB.
- docker compose --profile telemetry config --quiet : réussi.
- Collector 0.123.0 : validation de configuration et démarrage HTTP/gRPC réussis.
- Serveur local réel mémoire : ingestion HTTP, catégories de tokens, coût inconnu, retransmission,
  réglages et notification SSE vérifiés avec métadonnées synthétiques isolées.
- Passage OTLP/HTTP JSON → Collector → backend authentifié → mémoire vérifié réellement.
- git diff --check et taille des fichiers source modifiés : conformes.

Le premier essai HTTP a échoué pendant une recompilation concurrente supprimant temporairement
une classe ; le serveur a été relancé après compilation et le parcours rejoué avec succès.
Le premier essai Collector en réseau hôte a rencontré le port interne 8888 déjà occupé ; le test
a été rejoué avec les métriques internes désactivées dans une configuration temporaire.

### 12. Limites non résolues

Claude Code réel n'a pas été validé (exécutable absent du PATH). Codex a été lancé réellement,
mais avec un fournisseur local factice ; les événements observés ne fournissent pas l'identifiant
natif exigé par l'ingestion, donc la télémétrie Codex est rejetée. Le réglage mémoire n'est pas
durable. Les tests UI couvrent l'indicateur et le cycle de vie EventSource, sans navigateur réel.
Le parcours complet CLI → Collector → PostgreSQL → navigateur n'est pas validé. Le démarrage de
Compose complet n'a pas pu être rejoué pendant la reprise : la demande d'approbation automatique
du lancement Docker a échoué sur une limite d'usage et l'action n'a pas été exécutée. Ne pas
contourner ce contrôle. Ces points empêchent de considérer la fonctionnalité comme terminée.

### 13. Lancement

Définir TELEMETRY_TOKEN puis utiliser docker compose --profile telemetry up --build -d --wait.
Ce lancement complet reste à vérifier. Les instructions et restrictions des CLI figurent plus haut.

### 14. Git

Branche feature/telemetry créée depuis origin/dev après fetch. Modifications non committées ;
aucun push, aucune pull request et aucun merge exécuté. Travail préexistant : dépôt initialement propre.

### 15. Avant intégration dans dev

Valider les métadonnées réelles de chaque version supportée et terminer les points du §12.
Compléter les tests de flux et d'affichage, vérifier Docker Compose et le parcours complet,
puis relire le diff avec les limites inter-canaux visibles. La branche ne doit pas être promue
comme une implémentation complète tant que ces validations et développements manquent.
