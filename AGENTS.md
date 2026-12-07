# AGENTS.md — IA Token Scope

Instructions permanentes pour les agents de développement travaillant sur ce repository. Ce document est la source unique de ces instructions : il est lu par Codex (`AGENTS.md`) et importé par Claude Code (`CLAUDE.md` contient `@AGENTS.md`). Ne pas dupliquer son contenu ailleurs.

## 1. Structure du projet

### 1.1 Lire d'abord

**[docs/architecture.md](docs/architecture.md) est la référence de l'organisation du repository** : couches, sens des dépendances, rôle de chaque dossier, tableau « où mettre quoi ». Le lire avant toute modification. Chaque couche du backend contient aussi un `README.md` qui précise son contenu et ses interdits.

Documents de référence :

| Document | Rôle |
|---|---|
| `docs/PRD.md` | Spécification fonctionnelle et technique (version 1.1.0) |
| `docs/architecture.md` | Organisation du code et règles de dépendances |
| `docs/telemetry.md`, `docs/deployment.md` | Télémétrie OTLP ; déploiement sur un serveur |
| `AGENTS.md` (ce document) | Règles générales de développement |
| `Scala.md` | Conventions Scala et programmation fonctionnelle (§7), à lire avant toute modification du backend |
| `CLAUDE.md` | Point d'entrée Claude Code, qui importe `AGENTS.md` |
| `GUIDE_ENSEIGNANT.md`, `CONTRIBUTORS.md` | Guide d'évaluation (liens, tests rapides, import local ou télémétrie) et liste des contributeurs, à garder à jour |
| `README.md`, `backend/README.md`, `frontend/README.md` | Présentation et commandes, pour un lecteur humain |

### 1.2 État actuel (au 7 décembre 2026)

- **Backend :** sbt 1.13.1, Scala 3.10.1, ZIO 2.1.27 et ZIO HTTP 3.12.0. En mémoire ou sur PostgreSQL, l'API expose les comptes (connexion par session), les consommations, les statistiques, le catalogue, les projets, l'export CSV, la démonstration et l'import local Claude Code/Codex, ainsi que `/health`, `/health/ready`, `/docs` et `/openapi.json`.
- **Sous-projet `it`** (dossier `backend/integration-tests/`) : suites de contrat et tests de concurrence, d'import, de migrations et de contraintes sur PostgreSQL 18 via Testcontainers.
- **Frontend :** React 19, TypeScript, Vite, Tailwind CSS 4, Recharts, React Router et TanStack Query, versions fixées dans `frontend/package.json`. Page de connexion, écrans Dashboard, Requests, Projects et Settings ; le Playground n'est pas réalisé. Organisation dans `frontend/README.md` et `docs/architecture.md` §4.
- **Télémétrie :** réception OTLP de Claude Code et Codex par un Collector facultatif (profil Compose `telemetry`), authentifiée par le jeton personnel, activée par utilisateur, avec notifications SSE ; voir `docs/telemetry.md`.
- **Docker :** `docker-compose.yml` lance PostgreSQL, le backend issu de `backend/Dockerfile` et l'interface issue de `frontend/Dockerfile` (nginx, port 3000). La configuration d'exemple est dans `.env.example`. `scripts/seed-demo.sh` charge les données de démonstration sur demande dans un compte existant (`TOKENSCOPE_USERNAME`, `TOKENSCOPE_PASSWORD`).
- **Déploiement :** instance publique <https://tokenscope.romdev.cloud> sur un VPS, derrière le nginx de l'hôte, avec `docker-compose.prod.yml` (redémarrages, import local désactivé) ; procédure dans `docs/deployment.md`.
- **Documentation backend :** le README racine contient le démarrage, les exemples d'API et les explications sur les fonctions pures et la concurrence. La configuration détaillée est dans `backend/README.md`.
- **Branches :** `main` et `dev` ; le backend, le frontend, l'authentification et la télémétrie ont été intégrés depuis `feature/backend`, `feature/frontend`, `feature/auth` et `feature/telemetry` (adaptée sur `feature/telemetry-auth`) (voir §8.1).

Résumé du sens des dépendances (détail dans `docs/architecture.md`) :

- backend : `api → application → domain` et `infrastructure → application → domain`. `domain` ne dépend d'aucune autre couche ; seuls les parseurs purs de `domain/ingest` utilisent `zio.json`. `api` et `infrastructure` ne se connaissent pas ; `Main` et `AppLayers` assemblent les couches au point d'entrée ;
- frontend : `features → data, components, lib`. Seul `data/` appelle le backend, et `components` n'appelle jamais l'API ; aucun calcul de coût ni de statistique côté frontend.

Créer les dossiers au fur et à mesure des besoins, jamais vides. Toute nouvelle couche, tout nouveau dossier de premier niveau ou toute exception au sens des dépendances doit d'abord être validé, puis reporté dans `docs/architecture.md`.

### 1.3 Points d'entrée

- Backend : `backend/src/main/scala/tokenscope/Main.scala` charge la configuration et choisit le stockage via `AppLayers`. En mode PostgreSQL, il applique les migrations avant de démarrer le serveur sur `SERVER_PORT` (8080 par défaut).
- Frontend : `frontend/src/main.tsx` (Vite). En développement, le proxy Vite redirige `/api` vers le backend (`BACKEND_URL`, `localhost:8080` par défaut) ; dans Docker Compose, nginx sert l'interface sur le port 3000 et relaie `/api` vers le service `backend`.

### 1.4 Configuration, migrations, tests et documentation

- Configuration : uniquement par variables d'environnement, documentées dans `backend/README.md` et `.env.example` (PRD §15.3). Aucun secret versionné.
- Migrations : Flyway, appliquées automatiquement au démarrage en mode `postgres`. Ne jamais modifier une migration déjà appliquée : en ajouter une nouvelle.
- Tests : ZIO Test. `sbt test` ne doit dépendre ni de Docker ni de PostgreSQL. Les tests PostgreSQL vivent dans le sous-projet sbt `it`, dossier `backend/integration-tests/`. L'arborescence des tests reproduit celle du code testé.
- Documentation : `docs/PRD.md` (référence fonctionnelle), `docs/architecture.md` (organisation), les `README.md` (installation et utilisation), Swagger exposé sur `/docs`. Mettre à jour la documentation concernée dans la même modification que le code.

### 1.5 Commandes officielles

Les commandes backend marquées ✅ ont été exécutées avec succès le 4 décembre 2026. Les autres sont prévues par le PRD : les vérifier et mettre à jour ce tableau lorsqu'elles deviennent disponibles.

| Objectif | Commande |
|---|---|
| Compiler le backend ✅ | `cd backend && sbt compile` |
| Lancer l'API sans Docker ✅ | `cd backend && STORAGE=memory sbt run` (port : `SERVER_PORT`, 8080 par défaut) |
| Tests unitaires, de concurrence et d'API en mémoire ✅ | `cd backend && sbt test` |
| Tests d'intégration PostgreSQL ✅ | `cd backend && sbt it/test` (Docker requis) |
| Vérifier le formatage backend ✅ | `cd backend && sbt scalafmtCheckAll scalafmtSbtCheck it/scalafmtCheckAll` |
| Formater le backend ✅ | `cd backend && sbt scalafmtAll scalafmtSbt it/scalafmtAll` |
| Assembler le JAR autonome ✅ | `cd backend && sbt assembly` |
| Frontend en développement | `cd frontend && npm ci && npm run dev` |
| Vérification frontend ✅ (7 décembre) | `cd frontend && npm run lint && npx tsc -b && npm run build && npm test` |
| Stack avec le Collector de télémétrie ✅ | `docker compose --profile telemetry up --build -d --wait` |
| Déploiement serveur ✅ (7 décembre) | `docker compose -f docker-compose.yml -f docker-compose.prod.yml --profile telemetry up -d --wait` (voir `docs/deployment.md`) |
| Backend et PostgreSQL dans Docker ✅ | `docker compose up --build -d --wait` (lance aussi le frontend sur le port 3000) |

Avant de modifier le code, inspecter l'arborescence, les fichiers de configuration, les dépendances, les tests et les conventions déjà présents. Respecter les décisions documentées. Mettre à jour cette section dès que la structure réelle diverge de la cible ou évolue.

## 2. Contexte et objectifs du projet

IA Token Scope (TokenScope) est une application locale de suivi et d'analyse de la consommation de tokens des modèles d'intelligence artificielle. Il s'agit d'un projet universitaire de programmation fonctionnelle en Scala, à rendre le 7 décembre 2026. L'évaluation porte en priorité sur la concurrence, la simplicité, les tests unitaires, les commentaires, le README et la facilité d'installation.

Le périmètre comprend :

- Collecter, valider, enregistrer et consulter les consommations de tokens, par saisie manuelle, par l'API REST et, en P1, par import des journaux locaux de Claude Code et Codex (PRD FR-11).
- Distinguer les fournisseurs, modèles, projets et catégories de tokens : entrée, sortie, lecture et écriture en cache.
- Calculer les coûts à partir des tarifs configurés et les agréger sur différentes périodes.
- Présenter les indicateurs, historiques et filtres dans une interface web locale.

Hors périmètre du rendu : mode gateway ou proxy vers les API IA, collecteur distant, budgets (PRD §4.1 et §23). La réception OpenTelemetry locale décrite dans `docs/telemetry.md` a été validée le 7 décembre 2026. Ne pas les implémenter sans validation explicite.

Authentification (validée le 7 décembre 2026) : comptes à identifiant et mot de passe, session en mémoire portée par un cookie HttpOnly, données cloisonnées par utilisateur et catalogue commun. La sécurité reste volontairement simple (mots de passe non hachés) ; ne pas la complexifier sans validation.

Le projet doit privilégier une architecture fonctionnelle, simple, maintenable et testable, sans complexité d'infrastructure injustifiée.

### Stack technique retenue (PRD §8.2)

- Backend : Scala 3, ZIO 2, ZIO HTTP (API `Endpoint`), ZIO Schema, ZIO Streams, zio-json.
- Persistance : PostgreSQL via JDBC direct et HikariCP, avec appels encapsulés dans `ZIO.attemptBlocking`. Migrations Flyway. ZIO Quill est écarté.
- Stockage alternatif : `Ref[Store]` en mémoire, sélectionné au démarrage.
- Tests : ZIO Test, Testcontainers pour PostgreSQL.
- Frontend : React, TypeScript, Vite, Tailwind CSS, Recharts.
- Communication : API REST `/api/v1`, OpenAPI généré depuis les endpoints, Swagger UI.
- Exécution locale : Docker Compose, ou `sbt run` en mode mémoire.
- Versions exactes : fixées dans `backend/build.sbt` (backend) et `frontend/package.json` (frontend).

La première version est destinée à un usage local ou à un réseau de confiance, avec une authentification simple, sans architecture microservices. Ne pas introduire Redis, Kubernetes, un broker ou une infrastructure supplémentaire sans besoin démontré et validation. Le PRD et le périmètre accepté priment sur les fonctionnalités envisagées mais non validées.

## 3. Principes de développement obligatoires

### 3.1 Clean Code

- Écrire du code explicite, lisible, prévisible et compréhensible sans connaissance implicite de son auteur.
- Employer des noms précis, cohérents et liés au domaine métier. Éviter les abréviations obscures et les noms génériques.
- Favoriser les fonctions courtes, les expressions simples et les responsabilités clairement identifiables.
- Appliquer KISS : choisir la solution la plus simple répondant correctement au besoin.
- Appliquer DRY sans créer d'abstractions artificielles. Mutualiser uniquement les comportements véritablement communs.
- Appliquer YAGNI : ne pas développer de fonctionnalités, abstractions ou couches spéculatives.
- Éviter les nombres magiques, les chaînes de caractères métier dispersées et la configuration codée en dur.
- Écrire des commentaires pour expliquer une décision, une contrainte ou un comportement non évident, pas pour paraphraser le code. Le sujet exige un code commenté : commenter en priorité les invariants métier, les opérations atomiques et les choix de concurrence. Les tests n'ont pas besoin de commentaires.
- Respecter le formatage, les conventions de nommage et les outils de qualité du repository.
- Ne pas introduire de régression, de raccourci technique silencieux ou de TODO sans justification. Ne pas masquer les erreurs.

### 3.2 Principes SOLID

Appliquer les principes SOLID de manière pragmatique et adaptée à la programmation fonctionnelle.

| Principe | Règle |
|---|---|
| SRP — Single Responsibility | Une fonction, un module ou un composant possède une responsabilité cohérente et une raison principale d'évoluer. |
| OCP — Open/Closed | Permettre l'extension des comportements sans modifier inutilement le code métier stable. Exemple : un nouvel outil importé correspond à un nouvel analyseur de journaux, sans modification du calcul des coûts. |
| LSP — Liskov Substitution | Toute implémentation interchangeable respecte le contrat et les invariants de son abstraction. Les repositories mémoire et PostgreSQL passent la même suite de tests. |
| ISP — Interface Segregation | Préférer des interfaces et contrats ciblés plutôt que des abstractions regroupant des responsabilités sans rapport. |
| DIP — Dependency Inversion | Faire dépendre la logique métier des abstractions nécessaires, et non des détails d'infrastructure. |

Ne pas transformer SOLID en justification pour multiplier les classes, interfaces ou services sans nécessité. Les fonctions pures, types algébriques et compositions sont souvent préférables.

### 3.3 Séparation des responsabilités et taille des fichiers

- Aucun fichier de code source, de test ou de configuration maintenu manuellement ne doit dépasser 400 lignes physiques, commentaires et lignes vides compris. Exceptions : les fichiers générés automatiquement et les lockfiles, à ne pas modifier manuellement, ainsi que les documents de spécification (`PRD.md`).
- Anticiper la séparation avant d'atteindre la limite. Si un fichier existant la dépasse, signaler le problème et le découper de manière cohérente lors d'une modification pertinente, sans refactorisation hors périmètre non autorisée.
- Ne jamais contourner la limite par compression du code, suppression de lignes utiles ou déport arbitraire dans un fichier Utils.
- Séparer la logique métier, les entrées/sorties, l'accès aux données, le transport HTTP et la présentation.
- Les handlers HTTP et composants React orchestrent ou présentent ; ils ne portent ni règles métier complexes ni requêtes SQL directes.
- Organiser les modules selon leurs responsabilités et les frontières du domaine, en suivant `docs/architecture.md`.

### 3.4 Faible couplage, forte cohésion et injection de dépendances

- Privilégier un faible couplage entre modules et une forte cohésion à l'intérieur de chaque module.
- Injecter explicitement les dépendances, par paramètres ou par `ZLayer`.
- Injecter les services externes, l'accès à la base, la configuration, l'horloge (`Clock` ZIO) et les clients HTTP lorsque leur remplacement ou leur contrôle est utile, notamment en test.
- Éviter les singletons à état mutable, les dépendances globales implicites et les service locators qui cachent les dépendances.
- Les dépendances suivent des frontières explicites : le domaine ne dépend ni de l'interface HTTP, ni de React, ni d'une implémentation concrète de stockage.
- Interdire toute dépendance circulaire directe ou transitive, qu'elle implique modules, services, packages ou composants.
- Si un cycle apparaît, extraire un contrat ou une responsabilité cohérente, ou corriger le sens des dépendances. Ne pas le masquer avec des imports dynamiques ou de l'initialisation différée.

### 3.5 Code mort et dette technique

- Vérifier systématiquement les imports, variables, fonctions privées, composants, routes, dépendances et configurations inutilisés dans le périmètre modifié.
- Supprimer le code réellement mort, les duplications obsolètes, le code commenté devenu inutile et les traces de debug temporaires.
- Avant une suppression, vérifier les références indirectes : configuration, routes, réflexion, migrations, API publique et usages externes connus.
- Utiliser les outils de compilation, de lint et d'analyse statique disponibles pour détecter les problèmes (par exemple `-Wunused:all` côté Scala) ; ne pas désactiver leurs alertes pour les contourner.
- Ne pas supprimer du code potentiellement utilisé sur la seule base d'une recherche textuelle incomplète.
- Signaler la dette technique hors périmètre au lieu d'imposer une refonte non demandée.

## 4. Données réelles et intégrité métier

### 4.1 Interdiction des données mockées dans l'application

- Aucune fonctionnalité livrée ne doit reposer sur des données mockées, des tableaux statiques ou des réponses simulées présentées comme réelles.
- Le frontend appelle toujours l'API du backend. L'API lit et écrit dans le stockage configuré : PostgreSQL par défaut, ou le `Ref[Store]` en mémoire lorsque `STORAGE=memory` est explicitement choisi. Le mode mémoire est un mode d'exécution réel et non persistant, pas un mock.
- Ne jamais inventer un nombre de tokens, un coût, une réponse fournisseur ou un résultat de requête pour faire fonctionner une démonstration.
- Afficher un état vide, une erreur explicite ou une information indisponible lorsque la donnée réelle manque. Ne pas remplacer une erreur par un faux succès.
- Les données de démonstration exigées par le PRD (FR-09) sont autorisées, à trois conditions : elles sont chargées par un script distinct, portent toujours la source `DEMO` et sont identifiables comme telles dans l'interface. Elles ne doivent jamais être chargées automatiquement ni mélangées silencieusement aux données réelles.
- Les fixtures déterministes sont réservées aux tests. Un éventuel fournisseur simulé du Playground doit rester explicitement identifié (source `PLAYGROUND`) et isolé du parcours réel.

### 4.2 Exactitude des métriques IA

- Distinguer les valeurs remontées par le fournisseur des valeurs estimées. Une estimation doit être identifiée comme telle ; une donnée absente n'est pas zéro (`Option`, jamais `0` par défaut).
- Ne pas supposer que tous les fournisseurs utilisent les mêmes catégories de tokens. Normaliser selon le contrat du PRD (FR-04) : quatre compteurs disjoints (entrée hors cache, sortie, lecture en cache, écriture en cache). Chez OpenAI et Codex, les tokens en cache sont inclus dans l'entrée et doivent être soustraits.
- Valider les identifiants, compteurs, dates, devises et valeurs tarifaires. Interdire les compteurs négatifs et les conversions implicites incohérentes.
- Utiliser `BigDecimal` en Scala et `NUMERIC` en PostgreSQL pour les montants, et `Long` / `BIGINT` pour les compteurs. Pas de `Float` ni de `Double` pour les calculs financiers.
- Centraliser les règles de tarification, de conversion et d'arrondi dans une fonction pure ; tenir compte des unités (prix par million de tokens).
- Lorsqu'un tarif est inconnu, y compris un tarif de cache nécessaire au calcul, le coût est indisponible et non nul.
- Pour les abonnements (Claude Pro ou Max, ChatGPT Plus ou Pro), présenter le coût comme un équivalent au tarif API, jamais comme un montant facturé.
- Stocker les instants en UTC et gérer explicitement les fuseaux dans l'affichage et les agrégations.
- Traiter les erreurs, doublons, retries, limites et écritures concurrentes selon le contrat métier ; garantir l'idempotence lorsque le contrat la prévoit (UUID fourni par le client, UUID v5 à l'import).
- Ne jamais lire, stocker ni journaliser le contenu des conversations importées, ni les fichiers d'authentification des outils IA.

## 5. Stratégie de tests et validation des fonctionnalités

### 5.1 Tests obligatoires

Toute nouvelle fonctionnalité ou correction doit être accompagnée de tests adaptés au risque, au comportement et aux couches modifiées. Un bug corrigé doit, lorsque c'est possible, être couvert par un test de non-régression.

| Niveau | Attentes |
|---|---|
| Unitaires | Tester la logique métier pure, la validation, les calculs de coûts, la normalisation des tokens, l'analyse des journaux, les agrégations et les cas limites. |
| Concurrence | Tests A à H du PRD (§13.8), sans temporisation arbitraire, à l'aide des primitives ZIO (`Promise`, `CountDownLatch`, `foreachPar`). |
| Intégration | Vérifier les repositories et les migrations sur une véritable instance PostgreSQL de test (Testcontainers), isolée de toute base réelle. |
| API / contrat | Vérifier les routes, les schémas, les statuts HTTP, les erreurs, la sérialisation et les interactions avec la persistance. |
| Frontend | Vérifier les comportements utilisateur, les états de chargement, vides et d'erreur, les filtres et l'affichage des données issues du backend. Vérification manuelle acceptée pour le rendu (PRD §17.6). |
| Bout en bout | Pour les parcours critiques, vérifier la chaîne React → API Scala → PostgreSQL → restitution de l'information. |

### 5.2 Règles d'écriture des tests

- Tester le comportement et les invariants, pas des détails internes fragiles.
- Couvrir les cas nominaux, invalides, limites et erreurs ; tester la concurrence ou les reprises lorsque le risque le justifie.
- Écrire des tests déterministes, indépendants, reproductibles et lisibles, sans dépendance à l'ordre d'exécution ni à des délais arbitraires.
- Utiliser des données de test explicites, minimales, isolées et nettoyées. Ne jamais utiliser de données personnelles, de clés réelles, de base de production ni les vrais dossiers `~/.claude` ou `~/.codex`.
- Privilégier les services réels dans les tests d'intégration et de bout en bout. Ne pas mocker la persistance ou le backend pour prétendre avoir validé le parcours réel.
- Si un service IA externe doit être simulé dans un test unitaire isolé, le déclarer explicitement ; cela ne remplace pas un test d'intégration réel lorsque celui-ci est exigé.
- Ne pas modifier artificiellement les assertions, désactiver un test, ignorer une exception ou diminuer les exigences uniquement pour obtenir un résultat vert.
- Vérifier les cas de précision décimale, tokens absents, tarifs inconnus, dates, agrégations vides, doublons et accès concurrents.

### 5.3 Validation avant livraison

- Exécuter les tests ciblés pendant le développement, puis l'ensemble des suites pertinentes avant toute fusion.
- Compiler le backend et construire le frontend ; exécuter le formatage, le lint, la vérification de types et l'analyse statique lorsqu'ils existent (§1.5).
- Démarrer l'application dans l'environnement de développement et vérifier les parcours modifiés avec l'API et PostgreSQL réellement connectés.
- Valider les migrations sur une base de test et vérifier la compatibilité des contrats API et du frontend.
- Examiner le diff complet : logique, erreurs, sécurité, code mort, duplication, taille des fichiers et dépendances circulaires.
- Ne déclarer un test réussi que s'il a réellement été exécuté avec succès. Indiquer les commandes, les résultats et les vérifications non effectuées avec leur raison.
- Si un contrôle requis échoue ou ne peut pas être exécuté, la modification n'est pas prête à fusionner. Signaler le blocage et ne pas le dissimuler.

## 6. Robustesse, sécurité et qualité de l'architecture

- Valider les entrées aux frontières : HTTP, base, fournisseurs externes, journaux locaux. Ne jamais faire confiance aux données externes.
- Préférer des contrats typés, des erreurs explicites et une gestion cohérente des statuts HTTP (PRD §12).
- Ne pas exposer de secrets, de clés API, de stack traces sensibles ou de contenu de prompts dans les réponses et journaux.
- Conserver les secrets dans la configuration d'environnement prévue et ne jamais les versionner. Les fichiers de configuration d'exemple ne contiennent aucun secret.
- Utiliser des requêtes SQL paramétrées, des contraintes et des transactions adaptées aux invariants métier.
- Effectuer les agrégations et filtrages au niveau approprié ; éviter les requêtes N+1, la lecture non bornée de tables et les appels réseau inutiles.
- Encapsuler tout appel JDBC ou toute entrée/sortie bloquante dans `ZIO.attemptBlocking`, et acquérir les ressources avec `ZIO.acquireRelease` ou un `Scope`.
- Utiliser des timeouts et des retries bornés lorsque c'est pertinent ; ne pas relancer aveuglément une opération non idempotente ou susceptible d'être facturée plusieurs fois.
- Préserver la compatibilité des contrats API et documenter les changements intentionnels.
- Ajouter une dépendance uniquement si elle répond à un besoin réel, en vérifiant sa compatibilité, sa maintenance et les alternatives déjà disponibles.
- Privilégier les changements minimaux et cohérents ; ne pas reformater ni réécrire des modules sans rapport avec la demande.

## 7. Conventions de développement Scala

Les règles spécifiques au langage Scala et à la programmation fonctionnelle sont décrites dans [Scala.md — Conventions et bonnes pratiques Scala](./Scala.md).

La bibliothèque de persistance retenue est JDBC direct avec HikariCP (§2). Ni Doobie ni ZIO Quill ne doivent être introduits sans validation.

Avant toute modification du backend, lire ce document en complément d'AGENTS.md. Appliquer ses conventions de typage, d'immutabilité, de composition, de gestion des effets et des erreurs, de ZIO et de tests.

Les deux documents sont complémentaires : AGENTS.md fixe les règles générales du repository, Scala.md précise leur application au backend Scala. Toute incompatibilité avec le code existant ou une demande explicite doit être signalée, plutôt que résolue silencieusement par une dérogation.

## 8. Règles Git, branches et environnement de développement

### 8.1 Organisation des branches

- `main` : branche stable. Ne jamais y développer, y committer directement ni y pousser des modifications non validées.
- `dev` : branche d'intégration et de validation en environnement de développement.
- `feature/<nom>` : branche de fonctionnalité ; `fix/<nom>` : branche de correction ; `refactor/<nom>` : branche de refactorisation ciblée.
- Partir de `dev` pour les modifications et proposer leur intégration vers `dev` avant toute promotion vers `main`.
- Si la branche ou l'environnement attendu n'existe pas, vérifier les conventions réelles du repository et signaler la situation ; ne pas créer ni modifier une stratégie Git sans autorisation.

### 8.2 Workflow obligatoire

1. Inspecter le contexte, le PRD, le code concerné et l'état Git (`git status`, branche actuelle, changements existants).
2. Travailler dans une branche dédiée issue de `dev`, en préservant les modifications préexistantes de l'utilisateur.
3. Implémenter la modification avec ses tests et sa documentation éventuelle.
4. Exécuter les vérifications locales et tester les parcours dans l'environnement de développement, jamais directement en production ou sur `main`.
5. Relire le diff, supprimer les artefacts temporaires et vérifier les règles de ce document.
6. Exécuter toutes les vérifications requises avant de proposer une pull request vers `dev`.
7. Après intégration dans `dev`, valider à nouveau le résultat intégré. La promotion vers `main` exige une validation de la CI et de l'environnement de développement, puis une revue et une autorisation explicite.

### 8.3 Protection du repository

- Ne jamais fusionner, pousser, créer une pull request ou déployer sans demande ou autorisation explicite de l'utilisateur.
- Ne jamais utiliser de force-push, réécrire l'historique partagé, exécuter une suppression destructive ou annuler les modifications d'autrui sans autorisation explicite.
- Ne pas désactiver les protections de branches, les hooks, les checks CI ou les tests pour faire passer une modification.
- Privilégier des commits atomiques, cohérents, aux messages explicites. Ne pas committer de secrets, de builds (`target/`, `dist/`, `node_modules/`), de caches ni de fichiers temporaires.
- Ne pas utiliser une base de données de production pour effectuer des tests, ni exécuter de migration destructive sans validation explicite.
- Le dépôt doit être accessible à l'enseignant (Olivier) avant le 7 décembre 2026.

## 9. Definition of Done

Une tâche ne peut être présentée comme prête à fusionner que lorsque toutes les conditions applicables sont satisfaites :

- [ ] Le comportement répond au besoin et au périmètre du PRD, sans fonctionnalité hors sujet.
- [ ] Les données visibles sont réellement collectées ou persistées ; aucune donnée fictive n'est présentée comme réelle.
- [ ] Les responsabilités sont séparées, le couplage est faible et les dépendances circulaires sont absentes.
- [ ] Aucun nouveau fichier ou fichier modifié soumis à la règle du §3.3 ne dépasse 400 lignes.
- [ ] Aucun code mort connu, secret, artefact de debug ou dépendance inutile n'est introduit.
- [ ] Les erreurs, cas limites et risques de sécurité pertinents sont traités.
- [ ] Les comportements concurrents et les opérations atomiques sont commentés.
- [ ] Les tests unitaires, de concurrence, d'intégration et de bout en bout applicables sont présents et passent.
- [ ] Les builds, contrôles de qualité et migrations applicables réussissent.
- [ ] Le parcours modifié a été testé en environnement de développement.
- [ ] Les contrats, configurations et documents concernés (dont le §1 de ce fichier et le README) sont actualisés.
- [ ] Le diff est relu et la branche cible est `dev` avant toute promotion vers `main`.

Si un critère applicable est bloqué, le signaler explicitement. Ne pas présenter une tâche comme terminée ou prête à fusionner en masquant une validation manquante.

## 10. Communication de l'agent

À la fin de chaque tâche, fournir un résumé concis des modifications, des fichiers concernés, des commandes de validation réellement exécutées, de leurs résultats et des éventuels risques ou blocages.

Avant une décision structurante non documentée (changement d'architecture, ajout majeur de dépendance, modification incompatible d'un contrat ou opération Git destructive), exposer les options et demander validation. Ne jamais inventer l'état du repository, les résultats des tests ou des fonctionnalités non implémentées.
