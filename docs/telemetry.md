# Télémétrie Claude Code et Codex

La télémétrie enregistre les consommations au moment où Claude Code ou Codex appellent un modèle, sans attendre un import des journaux locaux. Elle s'ajoute à l'import local (PRD FR-11) sans le remplacer.

## Fonctionnement

```text
CLI (Claude Code, Codex) ──OTLP + Authorization: Bearer <jeton personnel>──▶ Collector (4317 gRPC, 4318 HTTP)
Collector ──filtre, supprime le contenu, relaie le jeton──▶ POST /api/v1/telemetry/v1/logs (OTLP/JSON)
Backend ──jeton ▶ utilisateur ▶ TelemetryParser ▶ TelemetryService ▶ repositories──▶ notification SSE
```

- **Collector** : OpenTelemetry Collector Contrib 0.123.0, service Compose facultatif (profil `telemetry`). Il accepte gRPC et HTTP, Protobuf et JSON, ne garde que les événements `api_request` de Claude Code et `codex.sse_event` / `response.completed` de Codex, efface le corps des logs et toute clé hors liste autorisée, puis exporte en OTLP/JSON vers le backend. Il ne réécrit pas l'en-tête `Authorization` : il relaie celui de chaque client, et ses lots ne mélangent jamais deux jetons (`metadata_keys`).
- **Identité** : le bearer est le **jeton de télémétrie personnel** de l'utilisateur, affiché dans Settings. Le backend retrouve le compte avec `AuthService.findUserByTelemetryToken` ; un jeton absent ou inconnu reçoit 401. Le compte interne `system` n'a pas de jeton utilisable.
- **Activation** : chaque utilisateur active ou coupe la réception de son compte dans Settings (`PUT /api/v1/telemetry/settings`, session requise). Elle est coupée par défaut. Un lot reçu pour un compte où elle est coupée reçoit 400.
- **Projet** : l'attribut de ressource `tokenscope.project_id` désigne un projet de l'utilisateur. Un projet d'un autre utilisateur ou inexistant fait rejeter l'enregistrement. Sans cet attribut, les consommations vont dans le projet « Telemetry » de l'utilisateur, créé au premier enregistrement.
- **Coût** : calculé par `CostCalculator` avec le tarif du catalogue. Un modèle inconnu est créé sans tarif ; le coût est alors indisponible, jamais nul.

## Configuration

Démarrer le Collector avec le reste de l'application :

```bash
docker compose --profile telemetry up --build -d --wait
```

Les ports OTLP ne sont publiés que sur `127.0.0.1`. Sur un serveur, nginx relaie `https://<domaine>/otlp/` vers le port HTTP du Collector, et l'adresse affichée est fixée par `OTLP_PUBLIC_ENDPOINT` (voir [deployment.md](deployment.md)). La page Settings affiche les réglages ci-dessous, déjà remplis avec le jeton de l'utilisateur, l'adresse du Collector et, au choix, un projet.

Claude Code, dans le shell, avant de démarrer une session :

```bash
export CLAUDE_CODE_ENABLE_TELEMETRY=1
export OTEL_LOGS_EXPORTER=otlp
export OTEL_EXPORTER_OTLP_PROTOCOL=http/protobuf
export OTEL_EXPORTER_OTLP_ENDPOINT=http://127.0.0.1:4318
export OTEL_EXPORTER_OTLP_HEADERS="Authorization=Bearer <jeton>"
export OTEL_RESOURCE_ATTRIBUTES=tokenscope.project_id=<uuid-du-projet>   # facultatif
```

Codex, dans `~/.codex/config.toml` :

```toml
[otel]
log_user_prompt = false
exporter = { otlp-http = { endpoint = "http://127.0.0.1:4318/v1/logs", protocol = "binary", headers = { "Authorization" = "Bearer <jeton>" } } }
```

Ne pas activer l'export des prompts, des réponses ou du détail des outils. TokenScope ne modifie jamais ces fichiers de configuration.

## Données lues

Pour Claude Code (`event.name` vaut `api_request` ; la documentation nomme l'événement `claude_code.api_request`, les deux formes sont acceptées) : `session.id`, `request_id` ou `client_request_id`, `model`, `event.timestamp`, `input_tokens`, `output_tokens`, `cache_read_tokens`, `cache_creation_tokens`, `duration_ms`. Les quatre compteurs sont obligatoires : un compteur absent n'est jamais remplacé par zéro.

Pour Codex : `conversation.id`, `model`, `event.timestamp`, `input_token_count`, `output_token_count`, `cached_token_count`, `cache_write_token_count`. Les tokens en cache sont inclus dans l'entrée et en sont soustraits. Une écriture en cache non nulle est rejetée, sa sémantique n'étant pas établie pour cet exporteur.

## Doublons et concurrence

- **Retransmissions** : l'identifiant de chaque ligne est un UUID v5 calculé à partir de l'utilisateur, de l'outil, de la session et de l'identifiant natif de la requête. Codex 0.167 n'envoie pas d'identifiant natif : l'horodatage de l'événement, conservé à l'identique par une retransmission, le remplace. La clé primaire et `insertAllIgnoringDuplicates` insèrent une seule fois un enregistrement reçu plusieurs fois, même en parallèle.
- **Activation et écritures** : un sémaphore ordonne les changements de réglage et les écritures. Quand la coupure est confirmée, aucun lot de cet utilisateur n'est encore en cours d'écriture.
- **Notifications** : `GET /api/v1/telemetry/events` (SSE, session requise) envoie `ready`, puis `usage-changed` après chaque insertion **pour cet utilisateur uniquement**, et un commentaire toutes les 15 s. Le hub est borné (64 éléments, les plus anciens sont abandonnés) et 32 flux au plus sont ouverts. Sans flux, le Dashboard recharge ses données toutes les 30 s.

## Limites connues

- **Double comptage télémétrie et import local** : une même requête reçue par télémétrie puis importée depuis les journaux locaux est comptée deux fois, car les deux canaux n'ont pas d'identifiant commun. Choisir l'un des deux canaux pour un outil donné.
- **Pertes possibles** : les files du Collector et du backend sont en mémoire et les nouvelles tentatives bornées (30 s). Un arrêt peut perdre des événements, sans conséquence sur les données déjà enregistrées.
- **Validation réelle** : le parcours a été vérifié le 7 décembre 2026 avec une session Claude Code réelle (`claude -p`, export `http/protobuf`) vers l'instance déployée : chaque appel au modèle est enregistré dans le compte du jeton et notifié au Dashboard en quelques secondes. Codex a été vérifié avec un export réel de Codex 0.167 (fixture), pas encore avec une session réelle.
- **Jeton erroné** : le Collector accepte le lot (200) avant que le backend ne le refuse (401) ; la CLI ne signale donc rien. Si rien n'arrive, vérifier le jeton affiché dans Settings et l'activation de la réception.
- **Modèles hors catalogue** : un alias de la CLI peut désigner un identifiant daté absent du catalogue (par exemple `claude-haiku-4-5-20251001`). Le modèle est créé sans tarif et le coût reste indisponible jusqu'à la saisie d'un tarif dans Settings (Models).
- Lors du premier essai, trois lots envoyés quelques secondes après le démarrage du Collector ont été refusés par le backend avec un 401. Le problème n'a pas pu être reproduit ensuite, y compris juste après un redémarrage du Collector ou avec des envois parallèles de plusieurs utilisateurs.

## Routes

| Route | Authentification | Rôle |
|---|---|---|
| `POST /api/v1/telemetry/v1/logs` | Bearer : jeton de télémétrie personnel | Lots OTLP/JSON relayés par le Collector, 1 Mio au plus ; succès partiel OTLP pour les enregistrements rejetés |
| `GET /api/v1/telemetry/status` | Session | Activation et dernier enregistrement accepté par outil (en mémoire ; ce n'est pas une preuve de configuration des CLI) |
| `PUT /api/v1/telemetry/settings` | Session | `{"enabled": true}` ou `false` pour le compte connecté |
| `GET /api/v1/telemetry/events` | Session | Notifications SSE, sans données de consommation |

## Références

- <https://code.claude.com/docs/en/monitoring-usage>
- <https://github.com/openai/codex/tree/main/codex-rs/otel>
- <https://opentelemetry.io/docs/specs/otlp/>
- <https://github.com/open-telemetry/opentelemetry-collector-contrib/tree/main/extension/headerssetterextension>
