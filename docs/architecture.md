# Architecture de TokenScope

Ce document explique comment le repository est organisé, ce que contient chaque dossier et où placer chaque nouveau morceau de code. Pour le *quoi* et le *pourquoi* fonctionnels, voir [PRD.md](./PRD.md).

## 1. Vue d'ensemble

La cible de TokenScope comprend les trois éléments ci-dessous. Le backend, les deux modes de stockage et le frontend sont présents.

```text
 Navigateur
 ┌────────────────────────────────────┐
│ frontend/   React + TypeScript     │
 └──────────────────┬─────────────────┘
                    │ HTTP / JSON  (/api/v1/...)
 ┌──────────────────▼─────────────────┐
 │ backend/   Scala 3 + ZIO           │
 │   api/              HTTP, JSON     │  EXPOSITION
 │   application/      cas d'usage    │  MÉTIER
 │   domain/           règles pures   │  MÉTIER (pur)
 │   infrastructure/   stockage, I/O  │  ACCÈS AUX DONNÉES
 └────────┬────────────────┬──────────┘
          │                │ lecture seule
 ┌────────▼────────┐ ┌─────▼──────────────────┐
 │ PostgreSQL      │ │ ~/.claude, ~/.codex    │
 │ ou mémoire      │ │ journaux locaux        │
 └─────────────────┘ └────────────────────────┘
```

Principe directeur : **toute la logique métier vit dans le backend**, dans `domain` et `application`. Le frontend affiche, la base stocke, et aucun des deux ne calcule de coût ni de statistique.

## 2. Carte du repository

```text
.
├── README.md            Point d'entrée : présentation, démarrage, liens
├── AGENTS.md            Règles pour les agents de développement (Codex, Claude Code)
├── CLAUDE.md            Importe AGENTS.md pour Claude Code
├── GUIDE_ENSEIGNANT.md  Guide d'évaluation : site déployé, tests rapides, où regarder
├── CONTRIBUTORS.md      Nom, prénom, email et contributions de chaque membre
├── Scala.md             Conventions Scala et programmation fonctionnelle
├── docs/
│   ├── PRD.md           Spécification fonctionnelle et technique
│   ├── architecture.md  Ce document
│   ├── deployment.md    Déploiement sur un serveur derrière nginx
│   └── telemetry.md     Réception OTLP de Claude Code et Codex
├── backend/             API REST Scala (détail en §3)
├── frontend/            Interface React + TypeScript + Vite (détail en §4)
├── scripts/             chargement des données de démonstration via l'API
├── docker-compose.yml   lancement de PostgreSQL, du backend et du frontend
├── docker-compose.prod.yml  surcharges pour un serveur (docs/deployment.md)
└── .env.example         variables d'environnement documentées
```

## 3. Backend

### 3.1 Dossiers sbt

Un projet sbt suit une convention fixe, héritée de Maven. La voici, dossier par dossier :

| Dossier ou fichier | Contenu | Versionné ? |
|---|---|---|
| `build.sbt` | Définition du build : versions, dépendances, sous-projets | Oui |
| `project/` | Configuration de sbt : `build.properties` (version) et `plugins.sbt` (scalafmt et sbt-assembly). Aucun code applicatif | Oui |
| `src/main/scala/` | Code de l'application | Oui |
| `src/main/resources/` | Fichiers non Scala embarqués, par exemple les migrations SQL (`db/migration/`) | Oui |
| `src/test/scala/` | Tests unitaires, de concurrence, de contrat et d'API en mémoire, exécutés par `sbt test`, sans Docker | Oui |
| `src/test/resources/` | Données de test, par exemple les journaux JSONL anonymisés (`fixtures/`) | Oui |
| `integration-tests/` | Sous-projet sbt séparé pour les tests sur un vrai PostgreSQL (Testcontainers). Lancé par `sbt it/test` ; nécessite Docker | Oui |
| `target/`, `project/target/`, `project/project/` | Sorties de compilation générées par sbt. Supprimables à tout moment | **Non** (`.gitignore`) |
| `.scalafmt.conf` | Règles de formatage | Oui |

Le chemin `src/main/scala/tokenscope/` est long, mais il est standard : `tokenscope` est le package racine, et tout le code applicatif se trouve sous ce dossier.

### 3.2 Les quatre couches

```text
backend/src/main/scala/tokenscope/
├── Main.scala         Charge la configuration et démarre le serveur
├── AppLayers.scala    Assemble les couches (ZLayer) du stockage et des services
├── domain/            MÉTIER PUR : règles, calculs, types
├── application/       MÉTIER ORCHESTRÉ : cas d'usage, contrats d'accès aux données
├── infrastructure/    ACCÈS AUX DONNÉES : PostgreSQL, mémoire, fichiers, configuration
└── api/               EXPOSITION HTTP : endpoints, JSON, codes de statut
```

Chaque dossier de couche contient un `README.md` qui détaille son organisation interne. En résumé :

| Couche | Responsabilité | Exemples | Interdit |
|---|---|---|---|
| `domain` | Règles métier et calculs, **fonctions pures** | `AIRequest`, `TokenUsage`, `computeCost`, validation, statistiques, Top N, analyse d'une ligne de journal | Effets ZIO, HTTP, SQL, fichiers, horloge système |
| `application` | Cas d'usage : enchaîner validation → calcul → stockage ; définir les **contrats** (traits) d'accès aux données | `RequestService`, `StatsService`, `ImportService`, `trait AIRequestRepository` | SQL, JDBC, ZIO HTTP, JSON |
| `infrastructure` | **Implémenter** les contrats d'`application` avec de vraies technologies | `PostgresAIRequestRepository`, `InMemoryStore`, lecture des fichiers `~/.claude`, `AppConfig` | Règles métier |
| `api` | Traduire HTTP ⇄ appels de services | Endpoints, DTO, conversion erreur métier → statut HTTP, Swagger | Règles métier, SQL |

### 3.3 Règle de dépendances

```text
        api ──────────┐
                      ▼
               application ──────▶ domain
                      ▲
 infrastructure ──────┘
           (implémente les traits d'application)

 Main et AppLayers ──▶ toutes les couches (assemblage uniquement)
```

- `domain` ne dépend d'aucune autre couche. `domain/ingest` fait exception à l'interdiction d'importer la famille ZIO : il utilise uniquement les décodeurs purs de `zio.json`.
- `application` dépend uniquement de `domain`.
- `infrastructure` et `api` dépendent d'`application` et de `domain`, **jamais l'une de l'autre**.
- `Main` choisit le stockage (`STORAGE`) et `AppLayers` assemble les implémentations. En mode PostgreSQL, Flyway applique les migrations avant l'amorçage du catalogue, puis le serveur démarre.

Ce sens unique permet de tester le métier sans base ni serveur, et de remplacer PostgreSQL par la mémoire sans toucher à une ligne de métier. Vérification rapide : un `import tokenscope.infrastructure` ou `import zio.http` dans `domain/` ou `application/` est une erreur d'architecture.

### 3.4 Exemple de parcours : enregistrer une consommation

```text
POST /api/v1/requests
  │
  ▼ api/            Décode le JSON en DTO, appelle le service
  ▼ application/    RequestService.create :
  │                   1. domain.validate(input)               → Either[AppError.Validation, ...]
  │                   2. repository: projet et modèle existent ?
  │                   3. domain.computeCost(usage, pricing)   → Option[BigDecimal]
  │                   4. repository.create(request)
  ▼ infrastructure/ INSERT PostgreSQL (ou Ref.modify en mémoire)
  ▲ api/            Erreur métier → 400/404/409 ; succès → 201 + JSON
```

### 3.5 Tests

Les tests reproduisent l'arborescence du code testé : le test de `domain/pricing/CostCalculator.scala` se trouve dans `src/test/scala/tokenscope/domain/pricing/CostCalculatorSpec.scala`.

| Où | Quoi | Commande |
|---|---|---|
| `src/test/scala/tokenscope/domain/` | Fonctions pures : coûts, validation, statistiques, analyse des journaux | `sbt test` |
| `src/test/scala/tokenscope/application/` | Services en mémoire et contrats partagés de stockage et d'import | `sbt test` |
| `src/test/scala/tokenscope/infrastructure/` | Repository mémoire, tests de concurrence en mémoire (PRD §13.8) | `sbt test` |
| `src/test/scala/tokenscope/api/` | Endpoints : statuts, JSON | `sbt test` |
| `integration-tests/src/test/scala/` | Contrats partagés, migrations et concurrence B, C, D, F, G et H sur PostgreSQL réel | `sbt it/test` |

### 3.6 Lecture des sessions locales

L'API transmet le déclenchement à `ImportService`. Le service verrouille l'exécution, demande au contrat `SessionScanner` les fichiers et leurs empreintes, puis fait analyser les lignes par les parseurs du domaine. L'infrastructure ne parcourt que les deux sous-dossiers de sessions et ouvre les fichiers en lecture seule. Des lots d'au plus 500 entrées passent par les repositories existants ; les UUID déterministes rendent la reprise après une interruption idempotente. Une seule couche de stockage est active pour le reste de l'application comme pour l'import.

## 4. Frontend

### 4.1 Organisation

Le frontend utilise React, TypeScript et Vite dans `frontend/`. Son organisation reprend la séparation des responsabilités du backend :

- **accès aux données** (`data/`) : appelle le backend ;
- **fonctionnalités** (`features/`) : assemble les données et l'affichage pour chaque page ;
- **affichage** (`components/`, `lib/`) : présente les données reçues.

Le dossier d'accès aux données s'appelle `data/` et non `api/`, pour éviter toute confusion avec le package `api/` du backend, qui joue le rôle inverse (il *reçoit* les requêtes HTTP).

```text
frontend/src/
├── main.tsx           Démarrage de l'application
├── app/               Routeur, layout (navigation latérale, thème), provider TanStack Query
├── data/              ACCÈS AUX DONNÉES : seul endroit qui appelle le backend
│   ├── httpClient.ts    fetch, query string, conversion des réponses d'erreur
│   ├── apiError.ts      ApiError (format PRD §12) et describeError (texte affiché)
│   ├── types.ts         Types TypeScript du contrat de l'API (DTO)
│   └── auth.ts, requests.ts, stats.ts, catalog.ts, imports.ts  une fonction par endpoint
├── features/          FONCTIONNALITÉS : une page et ce qui lui est propre
│   ├── queryKeys.ts     clés de cache ; une écriture invalide tout ce qui dérive des consommations
│   ├── auth/            Page de connexion, AuthGate, session courante ; changer de compte vide le cache
│   ├── dashboard/       DashboardPage, sections et graphiques spécifiques
│   ├── requests/        RequestsPage, tableau, formulaire, détail, suppression, export CSV
│   ├── projects/        ProjectsPage, création de projet
│   ├── settings/        SettingsPage, compte et jeton de télémétrie, modèles et tarifs, état de l'import
│   ├── imports/         Sync local sessions et rapport, chargement de la démonstration
│   └── filters/         Filtres partagés, conservés dans l'URL, et catalogue
├── components/        AFFICHAGE RÉUTILISABLE : cartes, badges, états, modale, champs, graphiques
└── lib/               Utilitaires d'affichage : formats, périodes UTC, couleurs, téléchargement
```

### 4.2 Règles

| Dossier | Peut utiliser | Ne doit jamais |
|---|---|---|
| `data/` | `fetch`, `types.ts` | Contenir du JSX ou de l'état React |
| `features/*/` | `data/`, `components/`, `lib/`, TanStack Query | Appeler `fetch` directement |
| `components/` | `lib/`, types de `data/types.ts` (`import type`) | Appeler l'API : il reçoit tout par ses props |
| `lib/` | Rien | Calculer un coût ou une statistique : c'est le travail du backend (PRD §7.9) |

Flux d'une page : `DashboardPage` → `useUrlFilters` (filtres lus dans l'URL) → `useQuery` → `data/stats.ts` → `GET /api/v1/stats` → les données sont passées en props aux sections du dashboard, puis à `components/StatCard`, `components/charts/...`.

Les erreurs suivent le même chemin : `data/` les convertit en `ApiError`, la fonctionnalité appelle `describeError`, et `components/States` affiche la description reçue en props (chargement, vide, erreur, backend indisponible, PRD §7.8).

Les types de `data/types.ts` reflètent le contrat OpenAPI exposé par le backend (`/docs`, `/openapi.json`). En cas de divergence, c'est le backend qui fait foi.

## 5. Où mettre quoi ?

| Je veux… | Emplacement |
|---|---|
| Ajouter une règle de calcul ou de validation | `backend/.../domain/` + test dans `src/test/.../domain/` |
| Ajouter un cas d'usage (par exemple « dupliquer un projet ») | `backend/.../application/service/` |
| Lire une nouvelle source de données (par exemple OpenCode) | Analyse pure dans `domain/ingest/`, lecture des fichiers dans `infrastructure/ingest/` |
| Changer le schéma de la base | Nouvelle migration `backend/src/main/resources/db/migration/V<n>__<description>.sql` |
| Ajouter un endpoint | `backend/.../api/` + déclaration dans `ApiDocs` pour Swagger |
| Ajouter une variable d'environnement | `infrastructure/config/AppConfig.scala` + `.env.example` + README |
| Ajouter une page | `frontend/src/features/<fonctionnalité>/` + route dans `app/` |
| Ajouter un composant visuel réutilisable | `frontend/src/components/` |
| Appeler un nouvel endpoint depuis le frontend | `frontend/src/data/` |

## Télémétrie

Le Collector est un service Compose facultatif (profil `telemetry`) qui relaie le jeton personnel de chaque client. `domain/ingest/TelemetryParser` décode les métadonnées autorisées (fonction pure) ; `application/service/TelemetryService` rattache les consommations à l'utilisateur du jeton, les persiste et notifie cet utilisateur. `TelemetrySettingsRepository` stocke l'activation par utilisateur, en mémoire ou en PostgreSQL. `api/TelemetryEndpoints` reçoit OTLP/JSON (route publique authentifiée par le jeton) et expose statut, activation et SSE derrière la session. Aucun SDK OpenTelemetry JVM ni nouvelle couche. Fonctionnement et limites : [telemetry.md](telemetry.md).
