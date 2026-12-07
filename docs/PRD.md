# TokenScope
## Local AI Usage & Cost Monitoring Platform

**Version :** 1.1.0  
**Type :** Application web locale, full-stack, open source  
**Contexte :** Projet universitaire de programmation fonctionnelle en Scala  
**Date limite de livraison :** 7 décembre 2026  
**Langage principal :** Scala 3  
**Frontend :** React / TypeScript  
**Base de données :** PostgreSQL  

---

# 1. Présentation générale

## 1.1. Contexte

L'utilisation croissante des grands modèles de langage (LLM), des assistants intelligents et des agents autonomes entraîne une multiplication des appels aux API d'intelligence artificielle.

Un développeur peut aujourd'hui utiliser simultanément plusieurs fournisseurs :

- OpenAI ;
- Anthropic ;
- Google Gemini ;
- DeepSeek ;
- Mistral AI ;
- OpenRouter ;
- des modèles hébergés localement ;
- d'autres fournisseurs compatibles.

Chaque fournisseur possède ses propres modèles, ses propres tarifs, ses propres mécanismes de consommation et ses propres outils de suivi.

Cette fragmentation rend difficile l'obtention d'une vision globale de la consommation des applications utilisant de l'intelligence artificielle.

Un développeur doit notamment pouvoir répondre aux questions suivantes :

- Combien de tokens mes applications consomment-elles ?
- Combien me coûtent mes appels aux modèles d'intelligence artificielle ?
- Quelle application consomme le plus de ressources ?
- Quel fournisseur représente la plus grande partie de mes dépenses ?
- Quels modèles sont les plus rapides ?
- Comment évolue ma consommation dans le temps ?
- Quel est le taux d'échec de mes requêtes ?
- Comment centraliser l'ensemble de ces données indépendamment du fournisseur utilisé ?

TokenScope répond à cette problématique en proposant une application locale de collecte, de stockage, d'analyse et de visualisation des consommations IA.

## 1.2. Vision du produit

TokenScope doit devenir un outil léger permettant aux développeurs de centraliser leurs métriques d'utilisation de l'intelligence artificielle dans un tableau de bord unique.

L'application s'inspire des plateformes de monitoring et d'observabilité des LLM telles que Langfuse, LangSmith, Helicone ou OpenRouter Analytics, sans chercher à reproduire toute leur complexité.

La première version doit privilégier :

- la simplicité ;
- la fiabilité ;
- la programmation fonctionnelle ;
- la gestion correcte de la concurrence ;
- la facilité d'installation ;
- la lisibilité du code ;
- la réutilisabilité du projet.

## 1.3. Proposition de valeur

Une seule application locale pour suivre les tokens, les coûts, les performances et les erreurs des différents modèles IA utilisés dans plusieurs projets.

TokenScope doit être indépendant des fournisseurs et permettre d'enregistrer aussi bien des consommations réelles que des données de démonstration.

## 1.4. Nature de l'application

TokenScope est une application web locale accessible depuis un navigateur.

Elle n'est pas destinée, dans sa première version, à être hébergée publiquement sur Internet.

Le frontend React est servi localement et communique avec une API REST développée en Scala. Les données sont conservées dans PostgreSQL.

Aucune application mobile, application native Electron ou application desktop Tauri n'est nécessaire.

## 1.5. Origine des données de consommation

Une interface de visualisation n'a de valeur que si les données lui parviennent. TokenScope reçoit les consommations par quatre canaux :

| Canal | Fonctionnement | Priorité |
|---|---|---|
| Saisie manuelle | Formulaire du frontend ou Swagger | P0 |
| Application externe | Une application développée par l'utilisateur appelle un fournisseur IA, puis envoie les métriques à `POST /api/v1/requests` | P0 |
| Import des sessions locales | Le backend lit les journaux que Claude Code et Codex écrivent déjà sur la machine (FR-11) | P1 |
| Playground | Le backend appelle lui-même un fournisseur IA | P1 |

Les outils comme Claude Code ou Codex appellent directement les fournisseurs IA : leur trafic ne passe jamais par TokenScope. En revanche, ils enregistrent la consommation de chaque appel dans des fichiers JSONL locaux. Ces fichiers constituent la source de données la plus simple et la plus fiable pour ces outils : aucune clé API, aucun proxy et aucune modification de la configuration de l'outil ne sont nécessaires.

## 1.6. Pourquoi une application web locale plutôt qu'Electron

L'accès aux fichiers locaux ne dépend pas de l'interface graphique, mais du processus qui lit les fichiers. Dans TokenScope, ce processus est le backend Scala, qui s'exécute sur la machine de l'utilisateur :

- en exécution directe (`sbt run`), il lit directement `~/.claude` et `~/.codex` ;
- avec Docker Compose, ces dossiers sont montés en lecture seule dans le conteneur backend.

Le navigateur ne fait qu'afficher les résultats. Electron n'apporterait donc aucune capacité supplémentaire de collecte, et imposerait :

- d'embarquer et de piloter une JVM en plus de Node.js ;
- un packaging propre à chaque système d'exploitation ;
- un déplacement de la logique vers JavaScript, au détriment du cœur Scala évalué.

Electron ou Tauri ne deviendraient pertinents que pour une distribution grand public sans Docker ni JVM, ce qui est hors du périmètre universitaire.

Si TokenScope était un jour hébergé sur un serveur distant, un petit collecteur local (CLI) lirait les journaux et les enverrait à l'API. Cette évolution est décrite en section 23.

---

# 2. Objectifs pédagogiques

Le projet doit avant tout répondre aux attentes du cours de programmation fonctionnelle en Scala.

## 2.1. Exigences universitaires

| Exigence | Application dans TokenScope |
|---|---|
| Utilisation de Scala | Backend intégralement développé en Scala 3 |
| Programmation fonctionnelle | Fonctions pures, immutabilité et composition |
| Gestion de la concurrence | Fibers ZIO, Ref atomique et transactions PostgreSQL |
| Création d'une API REST | Gestion des consommations IA |
| Ajout de données | POST |
| Consultation des données | GET |
| Modification des données | PUT |
| Suppression des données | DELETE |
| Export CSV | Export des consommations |
| Classement Top N | Classement des modèles IA |
| Stockage | PostgreSQL et repository en mémoire, sélectionnable au démarrage |
| Tests unitaires | ZIO Test |
| Documentation | README complet |
| Code commenté | Documentation des comportements non triviaux |
| Installation facile | Docker Compose, ou `sbt run` sans Docker en mode mémoire |
| Bonus Swagger | Documentation OpenAPI interactive |

Le stockage en mémoire proposé dans le sujet initial sera conservé sous la forme d'une seconde implémentation du repository, en complément de PostgreSQL.

Il constitue également un mode d'exécution à part entière (`STORAGE=memory`) : l'enseignant peut lancer l'API avec `sbt run` sans Docker ni PostgreSQL. Les données sont alors perdues à l'arrêt.

La consigne demande de « faire simple ». En cas d'arbitrage, la qualité du backend Scala, de la concurrence, des tests et du README prime toujours sur l'étendue du frontend.

## 2.2. Concepts Scala à démontrer

Le projet devra exploiter de manière pertinente les concepts suivants :

- `case class` pour les entités métier ;
- `enum` et types algébriques pour les états et les erreurs ;
- immutabilité des structures de données ;
- fonctions pures ;
- fonctions d'ordre supérieur ;
- pattern matching ;
- `Option` pour les valeurs facultatives ;
- `Either` pour la validation ;
- `map`, `flatMap`, `filter`, `foldLeft`, `groupBy` et opérations de tri ;
- traits et abstraction des interfaces ;
- composition de services ;
- gestion typée des erreurs ;
- effets ZIO ;
- injection de dépendances avec `ZLayer` ;
- exécution concurrente avec les fibers ZIO ;
- synchronisation atomique avec `Ref` ;
- exclusion mutuelle avec `Semaphore` et tâches périodiques avec `Schedule` (import local) ;
- traitement en flux avec ZIO Streams (lecture des journaux) ;
- gestion du cycle de vie des ressources.

Ces concepts doivent répondre à de véritables besoins du projet. Ils ne doivent pas être introduits artificiellement dans le seul but de complexifier le code.

## 2.3. Principe fondamental

Le frontend et PostgreSQL sont des composants complémentaires.

Le cœur du projet doit rester le backend Scala.

La logique métier, les calculs des coûts, les validations, les transformations de données, les statistiques et la gestion des erreurs doivent principalement être implémentés en Scala.

Le projet ne doit pas se résumer à un frontend React connecté à quelques requêtes SQL.

---

# 3. Utilisateurs cibles

## 3.1. Développeur indépendant

Un développeur possédant plusieurs applications intégrant des modèles d'intelligence artificielle.

Exemples :

- application mobile utilisant un LLM ;
- chatbot ;
- assistant intelligent ;
- outil de génération de contenu ;
- système RAG ;
- workflow automatisé.

Il souhaite connaître le coût réel ou estimé de ses utilisations.

## 3.2. Développeur de systèmes multi-agents

Un développeur exécutant plusieurs agents autonomes, potentiellement en parallèle.

Il souhaite identifier :

- les projets les plus consommateurs ;
- les modèles les plus utilisés ;
- les coûts générés ;
- les erreurs ;
- les différences de performances.

## 3.3. Utilisateur d'assistants de code

Un développeur qui utilise quotidiennement Claude Code ou Codex sur son poste.

Il souhaite savoir, sans rien configurer dans ces outils :

- combien de tokens il consomme par projet et par jour ;
- quelle part provient du cache ;
- ce que représenterait sa consommation au tarif API, par rapport à son abonnement.

## 3.4. Enseignant et évaluateur

L'enseignant doit pouvoir :

- cloner le dépôt ;
- démarrer facilement l'application ;
- consulter le code Scala ;
- exécuter les tests ;
- vérifier la gestion de la concurrence ;
- manipuler l'API ;
- visualiser les résultats dans le frontend.

Aucun compte auprès d'un fournisseur IA ni aucune clé API payante ne doit être nécessaire pour évaluer le projet.

---

# 4. Périmètre fonctionnel

## 4.1. Priorités

- **P0 — Obligatoire :** fonctionnalité indispensable au rendu.
- **P1 — Complémentaire :** fonctionnalité à réaliser après validation du socle P0.
- **P2 — Évolution future :** fonctionnalité hors périmètre du rendu universitaire.

| Fonctionnalité | Priorité |
|---|---|
| API REST CRUD des consommations | P0 |
| Persistance PostgreSQL | P0 |
| Repository en mémoire concurrent | P0 |
| Mode d'exécution en mémoire sans Docker | P0 |
| Calcul des coûts en Scala, tokens de cache inclus | P0 |
| Gestion des projets (API) | P0 |
| Catalogue des fournisseurs et modèles | P0 |
| Configuration des tarifs (API) | P0 |
| Dashboard React | P0 |
| Graphiques de consommation | P0 |
| Page Requests (historique) | P0 |
| Filtres et pagination | P0 |
| Export CSV | P0 |
| Classement Top N | P0 |
| Tests unitaires | P0 |
| Tests de concurrence | P0 |
| Données de démonstration | P0 |
| Docker Compose | P0 |
| README | P0 |
| Swagger / OpenAPI | P1 |
| Import des sessions locales Claude Code et Codex | P1 |
| Pages Projects et Settings du frontend | P1 |
| Playground avec fournisseur simulé | P1 |
| Playground avec un véritable LLM | P1 |
| Actualisation automatique | P1 |
| GitHub Actions | P1 |
| Gestion des budgets par projet | P2 |
| Alertes de dépassement | P2 |
| Authentification multi-utilisateur simple (comptes, session, données par utilisateur) | Réalisée (validée le 7 décembre 2026) |
| SDK Python, JavaScript et Scala | P2 |
| Collecteur CLI pour un serveur TokenScope distant | P2 |
| Réception OpenTelemetry (OTLP) de Claude Code et Codex | Réalisée (validée le 7 décembre 2026, voir `docs/telemetry.md`) |
| Import des sessions locales OpenCode | P2 |
| Import d'autres outils (Gemini CLI, Cursor, etc.) | P2 |
| Routage automatique entre fournisseurs | P2 |
| Fallback entre modèles | P2 |
| Suivi détaillé des agents et des traces | P2 |

## 4.2. Éléments explicitement exclus

La première version ne doit pas intégrer :

- une architecture microservices ;
- Kubernetes ;
- Redis ;
- Kafka ;
- un système complexe d'authentification (l'authentification simple réalisée ne hache pas les mots de passe et garde les sessions en mémoire) ;
- des abonnements ou des paiements ;
- un système d'organisations et de permissions ;
- une infrastructure cloud obligatoire ;
- un moteur d'entraînement de modèles IA ;
- une base de données vectorielle ;
- un système RAG ;
- une gestion complexe des secrets utilisateurs.

Une fonctionnalité supplémentaire ne doit jamais compromettre la stabilité du socle obligatoire.

---

# 5. Parcours utilisateurs

## 5.1. Premier lancement

1. L'utilisateur clone le dépôt GitHub.
2. Il démarre l'application avec Docker Compose.
3. PostgreSQL démarre.
4. Les migrations initialisent la base de données.
5. Le backend Scala démarre.
6. Le frontend devient accessible.
7. L'utilisateur ouvre `http://localhost:3000`.
8. Il peut créer son premier projet ou charger les données de démonstration.
9. Il consulte son tableau de bord.

## 5.2. Enregistrement manuel d'une consommation

1. L'utilisateur accède à la page Requests.
2. Il clique sur Add Request.
3. Il sélectionne un projet.
4. Il sélectionne un fournisseur et un modèle.
5. Il renseigne le nombre de tokens d'entrée et de sortie.
6. Il indique la latence et le statut.
7. Il valide le formulaire.
8. Le backend vérifie les données.
9. Le coût est calculé automatiquement.
10. La consommation est enregistrée dans PostgreSQL.
11. Les statistiques sont actualisées.

## 5.3. Enregistrement depuis une application externe

Une application externe effectue un appel auprès d'un fournisseur IA.

Elle récupère ensuite les informations de consommation et les transmet à TokenScope par HTTP.

TokenScope valide, calcule et stocke les métriques reçues.

L'application externe n'a pas besoin d'utiliser le frontend pour interagir avec TokenScope.

## 5.4. Consultation des statistiques

L'utilisateur ouvre le dashboard et sélectionne éventuellement :

- une période ;
- un projet ;
- un fournisseur ;
- un modèle.

L'ensemble des indicateurs et graphiques se met à jour en fonction des filtres sélectionnés.

## 5.5. Export des données

L'utilisateur sélectionne ses filtres puis clique sur Export CSV.

Le backend génère un fichier contenant toutes les consommations correspondant aux filtres, indépendamment de la pagination affichée dans le frontend.

## 5.6. Import des sessions Claude Code et Codex (P1)

1. L'utilisateur travaille normalement avec Claude Code ou Codex sur sa machine.
2. Ces outils écrivent leurs journaux dans `~/.claude/projects` et `~/.codex/sessions`.
3. L'utilisateur ouvre TokenScope et clique sur **Sync local sessions**, ou attend la synchronisation périodique si elle est activée.
4. Le backend parcourt les journaux, extrait les métriques de chaque appel et ignore le contenu des conversations.
5. Les projets sont déduits des dossiers de travail et créés automatiquement si nécessaire.
6. Les consommations déjà importées sont ignorées.
7. Le frontend affiche un rapport : fichiers lus, consommations importées, doublons ignorés, lignes illisibles.
8. Le dashboard reflète la consommation réelle de l'utilisateur.

Aucune action n'est requise dans Claude Code ou Codex. Avec Docker Compose, l'utilisateur doit seulement conserver les montages de volumes fournis (section 15.1).

---

# 6. Spécifications fonctionnelles

## FR-01 — Gestion des projets

**Priorité : P0**

Un projet représente une application ou un système utilisant des modèles IA.

Exemples :

- Presideo ;
- Olimi ;
- AI Agent ASO ;
- Personal Assistant ;
- Demo Project.

### Fonctionnalités

- Créer un projet.
- Lister les projets.
- Consulter les métriques associées à un projet.
- Sélectionner un projet lors de l'enregistrement d'une consommation.
- Filtrer le dashboard par projet.

### Données

- Identifiant UUID.
- Nom.
- Slug unique.
- Description facultative.
- Chemin local facultatif et unique, utilisé par l'import des sessions locales.
- Date de création.

### Règles métier

- Le nom ne peut pas être vide.
- Le slug doit être unique.
- Un projet doit exister avant de pouvoir lui associer une consommation.
- Exception : l'import des sessions locales (FR-11) crée automatiquement le projet correspondant à un dossier de travail inconnu. La correspondance se fait par chemin local et non par nom, car deux dossiers distincts peuvent porter le même nom.
- La suppression d'un projet n'est pas nécessaire dans le MVP afin de préserver l'historique.

### Critères d'acceptation

- Un projet valide peut être créé.
- Un doublon de slug est refusé.
- Le projet apparaît immédiatement dans les filtres.
- Un projet inconnu ne peut pas recevoir de consommation.

## FR-02 — Gestion des fournisseurs IA

**Priorité : P0**

Un fournisseur représente une plateforme fournissant un ou plusieurs modèles.

Le catalogue initial doit notamment permettre de représenter OpenAI, Anthropic, Google, DeepSeek, Mistral et les modèles locaux.

### Fonctionnalités

- Lister les fournisseurs.
- Associer des modèles à chaque fournisseur.
- Filtrer les consommations par fournisseur.
- Comparer les statistiques des fournisseurs.

L'ajout dynamique de fournisseurs personnalisés peut être réalisé en P1. Le catalogue initial est installé automatiquement.

Un fournisseur peut exister dans TokenScope sans intégration technique avec son API.

## FR-03 — Gestion des modèles IA

**Priorité : P0**

Un modèle est associé à un fournisseur et possède sa propre configuration tarifaire.

### Données

- Identifiant UUID.
- Identifiant du fournisseur.
- Nom affiché.
- Identifiant technique du modèle, par exemple `claude-opus-5-5`.
- Prix des tokens d'entrée par million.
- Prix des tokens de sortie par million.
- Prix des tokens lus en cache par million.
- Prix des tokens écrits en cache par million.
- Date de création.
- Date de dernière mise à jour.

### Fonctionnalités

- Lister les modèles.
- Ajouter un modèle à un fournisseur existant.
- Modifier ses tarifs.
- Consulter sa consommation.
- Filtrer les requêtes par modèle.
- Retrouver un modèle à partir du couple (slug du fournisseur, identifiant technique).

### Règles métier

- L'identifiant technique doit être unique au sein d'un fournisseur.
- Les tarifs doivent être positifs ou nuls.
- Les tarifs peuvent être inconnus.
- La tarification d'un modèle est connue dans son ensemble ou inconnue dans son ensemble : les prix d'entrée et de sortie sont tous deux renseignés ou tous deux absents.
- Les prix de cache sont facultatifs. Si une consommation contient des tokens de cache alors que le prix de cache correspondant est inconnu, son coût est inconnu. Aucun prix de substitution n'est appliqué : chez Anthropic, une lecture en cache coûte environ dix fois moins qu'un token d'entrée, et une approximation fausserait fortement les totaux.
- Le catalogue initial renseigne les prix de cache des modèles qu'il contient.
- Un tarif inconnu ne doit jamais être interprété comme un tarif gratuit.
- Les nouveaux tarifs ne doivent pas modifier rétroactivement les coûts historiques.
- Un modèle rencontré lors d'un import mais absent du catalogue est créé automatiquement avec une tarification inconnue. L'utilisateur peut ensuite la renseigner ; seules les consommations enregistrées après cette modification en bénéficient.

Les tarifs configurés dans TokenScope sont des valeurs fournies par l'utilisateur. Ils ne sont pas automatiquement synchronisés avec les tarifs officiels des fournisseurs.

## FR-04 — Enregistrement des consommations IA

**Priorité : P0**

Une consommation représente un appel individuel effectué auprès d'un modèle IA.

### Informations enregistrées

- Identifiant unique.
- Projet.
- Modèle.
- Tokens d'entrée hors cache.
- Tokens de sortie.
- Tokens lus en cache.
- Tokens écrits en cache.
- Latence en millisecondes, facultative.
- Statut de la requête.
- Source de la donnée.
- Coût calculé.
- Tarifs utilisés lors du calcul.
- Date de l'appel.
- Date d'enregistrement.
- Version de l'enregistrement.

### Normalisation des tokens

TokenScope utilise une représentation unique, dans laquelle les quatre compteurs sont disjoints :

| Champ TokenScope | Signification |
|---|---|
| `inputTokens` | Tokens d'entrée facturés au tarif normal, hors cache |
| `cacheReadTokens` | Tokens d'entrée lus depuis le cache |
| `cacheWriteTokens` | Tokens d'entrée écrits dans le cache |
| `outputTokens` | Tokens générés, raisonnement inclus |

Les fournisseurs ne comptent pas de la même manière :

- chez Anthropic, `input_tokens` exclut déjà les tokens de cache ;
- chez OpenAI, `cached_input_tokens` est inclus dans `input_tokens` et doit donc être soustrait ;
- chez OpenAI, `reasoning_output_tokens` est inclus dans `output_tokens` et ne doit pas être ajouté une seconde fois.

Cette conversion est réalisée par des fonctions pures dédiées, testées unitairement.

### Sources possibles

- `MANUAL` : donnée saisie depuis le frontend ou Swagger.
- `EXTERNAL` : donnée envoyée par une application externe.
- `DEMO` : donnée fictive utilisée pour la démonstration.
- `PLAYGROUND` : donnée issue du Playground, si celui-ci est implémenté.
- `CLAUDE_CODE` : donnée importée depuis les journaux locaux de Claude Code.
- `CODEX` : donnée importée depuis les journaux locaux de Codex.
- `CLAUDE_TELEMETRY` : donnée reçue par la télémétrie OTLP de Claude Code (voir `docs/telemetry.md`).
- `CODEX_TELEMETRY` : donnée reçue par la télémétrie OTLP de Codex.

### Statuts

- `SUCCESS` : appel réussi.
- `ERROR` : appel ayant échoué.

### Fonctionnalités

- Enregistrer une consommation.
- Consulter une consommation.
- Lister les consommations.
- Modifier une consommation.
- Supprimer une consommation.
- Trier et filtrer les consommations.
- Paginer les résultats.

### Règles de validation

- Le projet doit exister.
- Le modèle doit exister. Il peut être désigné soit par son UUID (`modelId`), soit par le couple (`provider`, `model`) contenant le slug du fournisseur et l'identifiant technique. Exactement une des deux formes doit être fournie.
- Les nombres de tokens ne peuvent pas être négatifs.
- La latence, lorsqu'elle est renseignée, ne peut pas être négative.
- Les statuts et sources doivent appartenir aux valeurs autorisées.
- Les dates doivent être valides.
- Les UUID doivent respecter leur format.
- Les tokens d'entrée et de sortie doivent être renseignés ensemble ou être tous les deux inconnus.
- Les tokens de cache sont facultatifs et valent zéro lorsqu'ils ne sont pas fournis, à condition que l'usage soit connu. Si l'usage est inconnu, ils ne peuvent pas être renseignés.
- Le coût est calculé par le backend et ne doit pas être accepté directement depuis le client.
- Les sources `CLAUDE_CODE` et `CODEX` sont réservées à l'import des sessions locales, `CLAUDE_TELEMETRY` et `CODEX_TELEMETRY` à la télémétrie : l'API publique les refuse.

Une requête en erreur peut avoir consommé des tokens. TokenScope ne doit donc pas supposer que toutes les requêtes en erreur sont gratuites.

## FR-05 — Calcul des coûts

**Priorité : P0**

Le coût d'une requête dépend des tokens consommés et des tarifs configurés pour le modèle.

### Formule

Coût d'entrée = tokens d'entrée × prix d'entrée / 1 000 000.

Coût de sortie = tokens de sortie × prix de sortie / 1 000 000.

Coût de lecture du cache = tokens lus en cache × prix de lecture du cache / 1 000 000.

Coût d'écriture du cache = tokens écrits en cache × prix d'écriture du cache / 1 000 000.

Coût total = somme des quatre coûts.

Le coût est inconnu si l'usage est inconnu, si la tarification du modèle est inconnue, ou si des tokens de cache sont présents alors que le prix de cache correspondant est inconnu. Un compteur de cache égal à zéro ne nécessite pas de prix de cache.

### Exemple

Pour un modèle fictif configuré avec les tarifs suivants :

| Paramètre | Valeur |
|---|---:|
| Prix d'entrée par million | 2 $ |
| Prix de sortie par million | 8 $ |
| Tokens d'entrée | 1 200 |
| Tokens de sortie | 350 |
| Coût d'entrée | 0,0024 $ |
| Coût de sortie | 0,0028 $ |
| Coût total | 0,0052 $ |

Ces tarifs servent uniquement d'exemple.

### Exigences techniques

- Utiliser `BigDecimal` en Scala.
- Utiliser `NUMERIC` dans PostgreSQL.
- Ne pas utiliser `Float` ou `Double` pour les montants financiers.
- Centraliser le calcul dans une fonction pure.
- Conserver jusqu'à douze décimales pour les coûts stockés.
- Effectuer l'arrondi au moment de la normalisation du résultat.
- Utiliser uniquement le dollar américain dans le MVP.
- Différencier un coût nul d'un coût inconnu.

### Conservation historique

Lors de l'enregistrement d'une consommation, les tarifs utilisés sont copiés dans la consommation.

Si le tarif du modèle change ultérieurement, les anciennes consommations conservent leurs coûts.

Si une consommation est modifiée sans changer de modèle, le coût est recalculé avec les tarifs historiques enregistrés.

Si le modèle est changé, les tarifs du nouveau modèle au moment de la modification sont utilisés.

### Limites

Le calcul constitue une estimation basée sur les tarifs configurés.

Le MVP gère les tokens de cache avec un prix unique de lecture et un prix unique d'écriture par modèle. Il ne distingue pas les durées de cache (par exemple 5 minutes et 1 heure chez Anthropic). Les écritures sont toutes valorisées au prix d'écriture configuré.

Le MVP ne gère pas les tarifs spécifiques aux traitements batch, aux outils (recherche web, etc.), aux images, à l'audio, aux paliers de contexte long ou aux autres frais spécifiques à certains fournisseurs.

### Abonnements

Un utilisateur de Claude Code ou de Codex avec un abonnement forfaitaire (Claude Pro ou Max, ChatGPT Plus ou Pro) ne paie pas ses appels au token. Pour ces consommations, le coût affiché est un **équivalent au tarif API**, et non le montant réellement facturé. Le frontend doit l'indiquer clairement.

## FR-06 — Dashboard analytique

**Priorité : P0**

Le dashboard constitue l'écran principal de TokenScope.

### Indicateurs principaux

- Nombre total de tokens consommés.
- Nombre de tokens d'entrée.
- Nombre de tokens de sortie.
- Nombre de tokens lus et écrits en cache.
- Coût total estimé.
- Nombre total de requêtes.
- Latence moyenne.
- Nombre de requêtes réussies.
- Nombre de requêtes en erreur.
- Taux de réussite.
- Nombre de consommations dont le coût est inconnu.

### Formules statistiques

Nombre total de tokens = somme des tokens d'entrée, de sortie, lus en cache et écrits en cache connus.

Le dashboard présente toujours la répartition entre ces quatre catégories. Pour Claude Code, les lectures en cache représentent souvent la grande majorité du total, et un chiffre unique serait trompeur.

Coût total estimé = somme des coûts connus.

Latence moyenne = somme des latences connues / nombre de requêtes dont la latence est connue.

Taux de réussite = nombre de requêtes réussies / nombre total de requêtes × 100.

Lorsque le nombre de requêtes est nul, le taux de réussite est affiché comme indisponible. Lorsqu'aucune latence n'est connue, la latence moyenne est affichée comme indisponible.

Les consommations dont les tokens sont inconnus ne sont pas comptabilisées dans les totaux de tokens. Le dashboard doit indiquer que les données sont partielles.

### Graphiques obligatoires

1. Évolution quotidienne des tokens d'entrée et de sortie.
2. Évolution quotidienne du coût estimé.
3. Répartition des tokens par fournisseur.
4. Répartition des coûts par modèle.
5. Classement des projets les plus consommateurs.
6. Comparaison des latences moyennes par modèle.

### Tableau des dernières consommations

Afficher au minimum les dix consommations les plus récentes avec :

- date ;
- projet ;
- fournisseur ;
- modèle ;
- tokens ;
- coût ;
- latence ;
- statut.

### Périodes disponibles

- Aujourd'hui.
- Sept derniers jours.
- Trente derniers jours.
- Période personnalisée.

La période par défaut correspond aux sept derniers jours calendaires, journée actuelle incluse, en UTC.

### Filtres

- Projet.
- Fournisseur.
- Modèle.
- Statut.
- Source.
- Période.

Tous les graphiques et indicateurs du dashboard doivent respecter les mêmes filtres.

## FR-07 — Classement Top N

**Priorité : P0**

Le backend doit permettre de classer les modèles selon différents critères.

Cette fonctionnalité répond directement à l'exercice de classement Top N proposé dans le sujet universitaire.

### Critères disponibles

- Nombre total de tokens consommés.
- Coût total estimé.
- Nombre de requêtes.
- Latence moyenne.

### Comportement

- Les classements de consommation, de coût et de volume sont triés par ordre décroissant.
- Le classement de latence moyenne est trié par ordre croissant.
- Seuls les modèles possédant des données exploitables pour la métrique sélectionnée sont classés. Par exemple, un modèle dont aucune latence n'est connue n'apparaît pas dans le classement par latence.
- En cas d'égalité, le second critère est l'identifiant technique du modèle, par ordre alphabétique, puis son UUID.
- Chaque résultat indique le nombre de requêtes utilisées dans le calcul.

### Implémentation attendue

Le classement doit être réalisé en Scala à l'aide d'opérations fonctionnelles telles que :

- `groupBy` ;
- `map` ;
- `foldLeft` ;
- `sortBy` ;
- `take`.

### Critères d'acceptation

- Le paramètre N accepte les valeurs comprises entre 1 et 100.
- Un classement vide retourne une liste vide.
- Si N dépasse le nombre de résultats disponibles, tous les résultats disponibles sont retournés.
- Les résultats respectent les filtres sélectionnés.

## FR-08 — Export CSV

**Priorité : P0**

L'utilisateur doit pouvoir exporter les consommations stockées.

### Colonnes attendues

- `id`
- `occurred_at`
- `project`
- `provider`
- `model`
- `source`
- `input_tokens`
- `output_tokens`
- `cache_read_tokens`
- `cache_write_tokens`
- `total_tokens`
- `input_price_per_million_usd`
- `output_price_per_million_usd`
- `cache_read_price_per_million_usd`
- `cache_write_price_per_million_usd`
- `cost_usd`
- `latency_ms`
- `status`

### Contraintes

- Encodage UTF-8.
- Présence d'une ligne d'en-tête.
- Échappement correct des séparateurs, guillemets et retours à la ligne.
- Protection des champs textuels contre les injections de formules dans les tableurs.
- Valeurs décimales avec un point comme séparateur.
- Dates au format ISO 8601.
- Valeurs inconnues représentées par des champs vides.
- Respect des filtres.
- Export de toutes les lignes correspondantes, pas seulement de la page actuelle.

Le nom du fichier doit respecter un format identifiable, par exemple `tokenscope-requests-2026-12-06.csv`.

## FR-09 — Données de démonstration

**Priorité : P0**

TokenScope doit pouvoir être testé sans clé API et sans dépenser d'argent.

Un script de démonstration doit générer ou importer un jeu de données déterministe contenant :

- plusieurs projets ;
- plusieurs fournisseurs ;
- plusieurs modèles ;
- plusieurs journées de consommation ;
- des requêtes réussies ;
- des requêtes en erreur ;
- différentes latences ;
- des coûts connus et inconnus.

Les données doivent être clairement identifiées avec la source `DEMO`.

L'exécution répétée du script ne doit pas créer de doublons.

## FR-10 — Playground IA

**Priorité : P1**

Le Playground est la dernière fonctionnalité à réaliser. L'import des sessions locales (FR-11) passe avant, car il fournit des données réelles sans clé API.

Le Playground permet d'envoyer un prompt à un modèle IA directement depuis TokenScope.

### Interface

- Sélecteur de projet.
- Sélecteur de fournisseur.
- Sélecteur de modèle.
- Zone de saisie du prompt.
- Paramètre de température, si pris en charge.
- Nombre maximal de tokens de sortie, si pris en charge.
- Bouton d'exécution.
- Zone d'affichage de la réponse.
- Indicateurs de consommation.

### Mode simulé

Un fournisseur simulé retourne une réponse de démonstration et des métriques déterministes.

Ce mode doit fonctionner sans Internet et sans clé API.

### Mode réel

L'intégration d'un seul fournisseur réel est suffisante pour le rendu.

Le backend doit :

1. Recevoir le prompt.
2. Valider les paramètres.
3. Appeler le fournisseur IA.
4. Mesurer la latence.
5. Récupérer les métriques d'utilisation retournées.
6. Calculer le coût estimé.
7. Enregistrer la consommation.
8. Retourner la réponse au frontend.

Les tokens doivent être récupérés depuis les métadonnées du fournisseur lorsqu'elles existent. Ils ne doivent pas être inventés.

En cas d'absence de métriques, la consommation de tokens reste inconnue.

Le mode réel est désactivé tant qu'une clé API n'est pas configurée explicitement.

### Confidentialité

Les prompts et les réponses générées ne sont pas conservés en base dans le MVP.

Seules les métadonnées de consommation sont enregistrées.

## FR-11 — Import des sessions locales Claude Code et Codex

**Priorité : P1**

### Objectif

Alimenter TokenScope avec la consommation réelle des assistants de code utilisés sur la machine, sans clé API, sans proxy et sans modifier la configuration de ces outils.

Le périmètre P1 couvre Claude Code et Codex. OpenCode est prévu en P2 (section 23) et réutilisera les mêmes mécanismes : UUID v5, insertion idempotente, création automatique des projets et des modèles, rapport d'import.

### Couverture des outils

Tous les outils n'exposent pas leur consommation. Constat établi le 4 décembre 2026 :

| Outil | Données de consommation locales | Prise en charge |
|---|---|---|
| Claude Code | Journaux JSONL, par appel | P1 |
| Codex | Journaux JSONL, par appel | P1 |
| OpenCode | Base SQLite, par message, coût compris | P2 |
| Gemini CLI | Aucun compteur dans les fichiers de conversation ; export OpenTelemetry disponible | P2, via un récepteur OTLP |
| Antigravity | Format propriétaire non documenté, sans compteur exploitable | Non prévu |
| LLM local (Ollama, etc.) | Compteurs présents dans les réponses HTTP, mais non conservés | Envoi par l'application (`POST /api/v1/requests`) |
| Chats web (claude.ai, ChatGPT, Gemini) | Aucun | Impossible |

TokenScope peut stocker et analyser la consommation de n'importe quel modèle. La collecte, en revanche, nécessite que l'outil expose ses compteurs, ainsi qu'un connecteur dédié.

### Sources lues

Les formats ci-dessous ont été constatés sur les versions installées au 4 décembre 2026. Ce ne sont pas des API publiques documentées : ils peuvent évoluer, et l'analyse doit donc être tolérante.

#### Claude Code

- Emplacement : `$CLAUDE_HOME/projects/<dossier-encodé>/<session>.jsonl`, avec `CLAUDE_HOME` qui vaut `~/.claude` par défaut.
- Lignes retenues : `type = "assistant"` contenant `message.usage`.
- Champs utilisés :

| Champ du journal | Usage dans TokenScope |
|---|---|
| `message.model` | Identifiant technique du modèle, fournisseur `anthropic` |
| `message.usage.input_tokens` | `inputTokens` |
| `message.usage.output_tokens` | `outputTokens` |
| `message.usage.cache_read_input_tokens` | `cacheReadTokens` |
| `message.usage.cache_creation_input_tokens` | `cacheWriteTokens` |
| `timestamp` | `occurredAt` |
| `cwd` | Projet |
| `message.id`, `requestId` | Clé de déduplication |

- Particularité : une même réponse de l'API peut être écrite sur plusieurs lignes portant le même `message.id`, avec le même usage. Elle ne doit être comptée qu'une seule fois.
- Les messages d'erreur de l'API éventuellement présents sont importés avec le statut `ERROR`.

#### Codex

- Emplacement : `$CODEX_HOME/sessions/AAAA/MM/JJ/rollout-*.jsonl`, avec `CODEX_HOME` qui vaut `~/.codex` par défaut.
- Lignes `turn_context` : fournissent `model` et `cwd` pour les événements qui suivent.
- Lignes `event_msg` de type `token_count` : `payload.info.last_token_usage` fournit l'usage du dernier appel.

| Champ du journal | Usage dans TokenScope |
|---|---|
| `model` (dans `turn_context`) | Identifiant technique du modèle, fournisseur `openai` |
| `last_token_usage.input_tokens − cached_input_tokens` | `inputTokens` |
| `last_token_usage.cached_input_tokens` | `cacheReadTokens` |
| `last_token_usage.cache_write_input_tokens`, si présent | `cacheWriteTokens` |
| `last_token_usage.output_tokens` | `outputTokens`, raisonnement inclus |
| `timestamp` | `occurredAt` |
| `cwd` (dans `turn_context`) | Projet |

- Particularité : un événement `token_count` peut être répété sans nouvel appel. Un événement n'est retenu que si `total_token_usage` a augmenté depuis l'événement précédent de la même session.

### Données non lues

Le contenu des messages (prompts, réponses, code, résultats d'outils) n'est jamais extrait, stocké ni journalisé. Seules les métadonnées listées ci-dessus sont lues. Les fichiers d'authentification (`auth.json`, etc.) ne sont jamais ouverts.

### Déduplication et idempotence

Chaque consommation importée reçoit un UUID déterministe (UUID version 5) calculé à partir de :

- l'outil (`claude-code` ou `codex`) ;
- pour Claude Code : `message.id` et `requestId` ;
- pour Codex : l'identifiant de session, puis le `timestamp` et le total cumulé de l'événement retenu.

Relire les mêmes fichiers produit les mêmes UUID. L'insertion utilise la contrainte de clé primaire (`ON CONFLICT (id) DO NOTHING` en PostgreSQL, `Ref.modify` en mémoire). Un import peut donc être relancé autant de fois que nécessaire sans créer de doublons, y compris lorsque deux imports s'exécutent simultanément.

### Projets

- Le projet est déterminé par le dossier de travail (`cwd`).
- Si aucun projet n'a ce chemin local, un projet est créé automatiquement. Son nom est le dernier segment du chemin, et son slug est rendu unique par un suffixe si nécessaire.
- La création automatique doit être sûre en cas d'appels concurrents : deux fichiers d'un même dossier analysés en parallèle ne créent qu'un seul projet. Cette garantie repose sur la contrainte d'unicité de `local_path` en PostgreSQL et sur `Ref.modify` en mémoire.

### Valeurs par défaut

- Latence : inconnue, car les journaux ne la fournissent pas.
- Statut : `SUCCESS`, sauf erreur explicite.
- Source : `CLAUDE_CODE` ou `CODEX`.
- Modèle inconnu du catalogue : créé automatiquement avec une tarification inconnue (FR-03).

### Déclenchement

- Manuel : `POST /api/v1/imports/local` ou bouton **Sync local sessions**.
- Périodique, facultatif : un fiber ZIO relance l'import selon `IMPORT_INTERVAL` (par exemple `5m`). Il est désactivé par défaut.
- Un seul import peut s'exécuter à la fois. Une demande reçue pendant un import en cours retourne `409 Conflict` avec l'état de l'import en cours.

### Import incrémental

Pour éviter de relire tout l'historique à chaque synchronisation, le backend conserve en mémoire, dans un `Ref`, la date de modification et la taille de chaque fichier déjà traité. Un fichier inchangé est ignoré.

Cet état n'est pas persisté : après un redémarrage, le premier import relit tous les fichiers. L'idempotence garantit l'absence de doublons ; seul le temps de traitement est plus long.

### Robustesse

- Une ligne JSON invalide ou incomplète est ignorée et comptabilisée. Elle n'interrompt pas l'import.
- Un dossier source absent (outil non installé, volume non monté) n'est pas une erreur : la source est signalée comme indisponible dans le rapport.
- La dernière ligne d'un fichier en cours d'écriture peut être tronquée. Elle est alors ignorée et sera relue lors de l'import suivant.

### Rapport d'import

```json
{
  "startedAt": "2026-12-05T14:00:00Z",
  "finishedAt": "2026-12-05T14:00:03Z",
  "sources": [
    {
      "tool": "CLAUDE_CODE",
      "available": true,
      "filesScanned": 42,
      "filesSkippedUnchanged": 30,
      "imported": 1250,
      "duplicates": 3400,
      "invalidLines": 2
    },
    {
      "tool": "CODEX",
      "available": false,
      "filesScanned": 0,
      "filesSkippedUnchanged": 0,
      "imported": 0,
      "duplicates": 0,
      "invalidLines": 0
    }
  ],
  "projectsCreated": 3,
  "modelsCreated": 1
}
```

### Critères d'acceptation

- Un import sur un jeu de fichiers de test produit exactement les consommations attendues.
- Deux imports successifs du même jeu ne créent aucun doublon.
- Deux imports lancés simultanément ne créent aucun doublon : l'un est refusé ou les deux aboutissent au même état final.
- Les lignes dupliquées de Claude Code ne sont comptées qu'une fois.
- Les événements `token_count` répétés de Codex ne sont comptés qu'une fois.
- La normalisation OpenAI soustrait correctement les tokens de cache des tokens d'entrée.
- Aucun contenu de conversation n'apparaît en base ni dans les journaux du backend.
- L'absence de `~/.claude` ou de `~/.codex` ne provoque pas d'erreur.

---

# 7. Spécifications du frontend

## 7.1. Choix technologiques

- React.
- TypeScript.
- Vite.
- Tailwind CSS.
- Recharts.
- React Router.
- Lucide React pour les icônes.
- TanStack Query, si nécessaire, pour la gestion des requêtes et du cache serveur.

Le frontend doit rester simple, léger et indépendant de toute plateforme d'hébergement spécifique.

Next.js et le rendu côté serveur ne sont pas nécessaires pour cette application locale.

## 7.2. Direction artistique

L'interface doit reprendre les codes visuels des outils modernes destinés aux développeurs.

Références :

- tableaux de bord analytiques ;
- interfaces d'administration SaaS ;
- outils d'observabilité ;
- consoles de gestion d'API.

### Principes

- Design minimaliste.
- Navigation latérale.
- Cartes statistiques.
- Graphiques lisibles.
- Typographie sobre.
- Palette de couleurs limitée.
- Couleurs cohérentes entre les fournisseurs.
- Mise en évidence des erreurs.
- Priorité à la lisibilité des données.

Le mode sombre est souhaitable, mais ne constitue pas une exigence bloquante.

## 7.3. Structure de navigation

| Route | Page | Priorité |
|---|---|---|
| `/` | Dashboard | P0 |
| `/requests` | Historique des consommations | P0 |
| `/projects` | Gestion des projets | P1 |
| `/settings` | Fournisseurs, modèles, tarifs et import des sessions locales | P1 |
| `/playground` | Test de modèles IA | P1 |

Tant que les pages Projects et Settings ne sont pas réalisées, la création de projets et la configuration des tarifs se font par l'API, via Swagger ou `curl`. Le frontend P0 se limite volontairement au Dashboard et à la page Requests.

## 7.4. Écran Dashboard

Le dashboard doit être organisé en cinq sections.

### Section A — En-tête

- Titre Dashboard.
- Sélecteur de période.
- Sélecteurs de projet et de fournisseur.
- Bouton Refresh.
- Bouton Export CSV.
- Bouton Sync local sessions (P1), suivi d'un résumé du rapport d'import.

### Section B — Indicateurs

Quatre cartes principales :

- Total Tokens.
- Estimated Cost.
- Total Requests.
- Average Latency.

Des indicateurs secondaires présentent le taux de réussite et la couverture des données de consommation.

### Section C — Graphiques temporels

- Graphique des tokens d'entrée et de sortie.
- Graphique des coûts estimés.

### Section D — Répartition et classement

- Répartition par fournisseur.
- Classement des modèles.
- Consommation par projet.

### Section E — Activité récente

Tableau des dernières requêtes.

## 7.5. Écran Requests

### Tableau principal

Colonnes :

- date ;
- projet ;
- fournisseur ;
- modèle ;
- input tokens ;
- output tokens ;
- total tokens ;
- coût ;
- latence ;
- statut ;
- actions.

### Actions

- Ajouter une consommation.
- Consulter ses détails.
- Modifier une consommation.
- Supprimer une consommation.
- Filtrer les résultats.
- Trier les résultats.
- Changer de page.
- Exporter les résultats.

La suppression doit nécessiter une confirmation explicite.

En cas de modification concurrente, l'utilisateur doit être informé que les données ont changé et doit pouvoir recharger leur nouvelle version.

## 7.6. Écran Projects

Chaque projet affiche :

- son nom ;
- sa description éventuelle ;
- son nombre de requêtes ;
- sa consommation totale ;
- son coût estimé ;
- sa date de création.

Un bouton Create Project permet de créer un nouveau projet.

La sélection d'un projet permet d'accéder au dashboard filtré sur celui-ci.

## 7.7. Écran Settings

Cette page permet de consulter les fournisseurs, d'ajouter des modèles et de configurer leurs tarifs.

Les modèles créés automatiquement par un import, dont la tarification est inconnue, doivent être mis en évidence.

Les prix doivent être explicitement exprimés en dollars par million de tokens.

Une information doit préciser que les changements de tarifs n'affectent pas les consommations historiques.

## 7.8. États d'interface

Chaque écran doit gérer :

- chargement ;
- succès ;
- absence de données ;
- erreur réseau ;
- erreur de validation ;
- indisponibilité du backend.

En cas d'absence de consommations, afficher une invitation à enregistrer une première requête ou à charger les données de démonstration.

L'interface ne doit pas afficher de statistiques fictives en prétendant qu'elles proviennent de la base réelle.

## 7.9. Synchronisation frontend/backend

Après une création, modification ou suppression réussie :

- le tableau concerné doit être actualisé ;
- les statistiques dépendantes doivent être invalidées ou rechargées ;
- les filtres actifs doivent être conservés.

Le backend constitue la source de vérité.

Les coûts et statistiques ne doivent pas être recalculés indépendamment dans le frontend, excepté les transformations nécessaires à leur affichage.

L'actualisation automatique toutes les dix secondes peut être ajoutée en P1.

Aucun WebSocket n'est nécessaire pour le MVP.

---

# 8. Architecture technique

## 8.1. Architecture générale

Le système repose sur trois composants principaux.

**Frontend React**

Responsable de l'interface, des interactions utilisateurs, des graphiques et de la communication HTTP.

**Backend Scala**

Responsable du traitement métier, de la validation, des calculs, de la concurrence et de la persistance.

**PostgreSQL**

Responsable du stockage durable et de l'intégrité relationnelle.

Le backend peut également communiquer avec des fournisseurs IA externes si le Playground réel est activé.

Il peut enfin lire, en lecture seule, les journaux locaux de Claude Code et de Codex (FR-11).

```text
 Claude Code ──écrit──▶ ~/.claude/projects/*.jsonl ─┐
 Codex       ──écrit──▶ ~/.codex/sessions/*.jsonl  ─┤ lecture seule
                                                    ▼
 Application externe ──POST /api/v1/requests──▶  Backend Scala (ZIO) ──▶ PostgreSQL
                                                    ▲                      ou Ref en mémoire
 Navigateur (React) ────────GET /api/v1/...─────────┘
```

## 8.2. Stack backend

| Technologie | Responsabilité |
|---|---|
| Scala 3 | Langage principal |
| ZIO 2 | Effets, concurrence et composition |
| ZIO Streams | Lecture ligne à ligne des journaux JSONL lors de l'import |
| ZIO HTTP, API `Endpoint` | Serveur REST et génération OpenAPI |
| ZIO Schema | Schémas, sérialisation JSON et OpenAPI |
| zio-json | Analyse tolérante des journaux JSONL |
| JDBC + HikariCP | Accès PostgreSQL et pool de connexions borné |
| Flyway | Migrations de base de données |
| ZIO Test | Tests unitaires, de concurrence et d'intégration |
| Testcontainers | Instance PostgreSQL réelle pour les tests d'intégration |
| sbt | Compilation et gestion des dépendances |
| Swagger UI | Documentation interactive, fournie par ZIO HTTP |

Les versions exactes des dépendances doivent être fixées dans le dépôt et vérifiées ensemble avant de poursuivre le développement.

### Choix structurants

- **JDBC direct plutôt que ZIO Quill.** Les macros de Quill sous Scala 3 allongent la compilation et produisent des erreurs difficiles à diagnostiquer, un risque inacceptable avec un délai de trois jours. Les requêtes sont écrites en SQL paramétré (`PreparedStatement`) et exécutées dans `ZIO.attemptBlocking`, qui les isole sur le pool de threads bloquants. Les connexions sont acquises avec `ZIO.acquireRelease`.
- **API `Endpoint` de ZIO HTTP dès le départ.** Les endpoints sont décrits comme des valeurs, dont ZIO HTTP dérive à la fois le routage et la spécification OpenAPI. Swagger, classé P1, est ainsi presque gratuit. Le rendre possible après coup obligerait à réécrire toutes les routes.
- **Montants en chaînes JSON.** Un `Schema` personnalisé sérialise les `BigDecimal` en chaînes de caractères (section 11.1).

## 8.3. Architecture applicative

Le backend adopte une architecture monolithique modulaire inspirée de l'architecture hexagonale, sans multiplier inutilement les abstractions.

### Couche Domain

Contient :

- entités métier ;
- types métier ;
- erreurs métier ;
- règles de validation ;
- fonctions de calcul ;
- fonctions statistiques ;
- analyse des lignes de journaux Claude Code et Codex, et normalisation des tokens : fonctions pures `String => Either[ParseError, Option[ImportedUsage]]`.

Cette couche ne dépend ni de PostgreSQL ni du serveur HTTP, ni du système de fichiers.

Les fonctions de calcul doivent être pures.

### Couche Application

Contient :

- services métier ;
- cas d'utilisation ;
- orchestration des opérations ;
- interfaces des repositories ;
- interfaces des fournisseurs IA.

Cette couche manipule les effets ZIO.

### Couche Infrastructure

Contient :

- repository PostgreSQL ;
- repository en mémoire ;
- configuration du pool de connexions ;
- migrations ;
- implémentations des clients IA ;
- parcours des dossiers de journaux et lecture des fichiers en streaming ;
- accès aux variables d'environnement.

### Couche API

Contient :

- endpoints HTTP ;
- DTO ;
- codecs JSON ;
- conversion des erreurs métier en réponses HTTP ;
- parsing des filtres ;
- documentation OpenAPI.

La couche API ne doit pas contenir les calculs métier.

## 8.4. Règles de dépendances

- Domain ne dépend d'aucune infrastructure.
- Application dépend de Domain et des interfaces nécessaires.
- Infrastructure implémente les interfaces de l'application.
- API appelle les services de l'application.
- Main assemble les dépendances avec ZLayer.

Il ne doit exister aucun cycle de dépendances entre les couches.

## 8.5. Repositories

Le repository des consommations doit exposer un contrat commun.

Exemple indicatif :

```scala
trait AIRequestRepository {
  def create(
    request: AIRequest
  ): IO[RepositoryError, AIRequest]

  def findById(
    id: UUID
  ): IO[RepositoryError, Option[AIRequest]]

  def findAll(
    filters: RequestFilters
  ): IO[RepositoryError, List[AIRequest]]

  def update(
    request: AIRequest,
    expectedVersion: Long
  ): IO[RepositoryError, AIRequest]

  def delete(
    id: UUID,
    expectedVersion: Long
  ): IO[RepositoryError, Unit]
}
```

Des méthodes spécifiques de pagination peuvent compléter ce contrat.

Deux méthodes s'y ajoutent pour l'import :

- `insertAllIgnoringDuplicates(requests: Chunk[AIRequest]): IO[RepositoryError, Int]` insère un lot et retourne le nombre de lignes réellement insérées ;
- `findOrCreateProjectByPath` et `findOrCreateModel` (dans les repositories correspondants) recherchent l'entité et la créent si elle n'existe pas, de façon atomique.

### Modèle de lecture enrichi

Les filtres par fournisseur, les statistiques et l'export CSV ont besoin du nom du projet, du modèle et du fournisseur, que `AIRequest` ne contient pas. Le repository expose donc un modèle de lecture :

```scala
final case class RequestView(
  request: AIRequest,
  projectName: String,
  modelIdentifier: String,
  providerId: UUID,
  providerSlug: String
)
```

En PostgreSQL, il est produit par **une seule** requête avec jointures. Les fonctions statistiques travaillent sur `List[RequestView]`.

### InMemoryStore

Utilise une seule référence ZIO contenant tout l'état :

```scala
final case class Store(
  projects: Map[UUID, Project],
  providers: Map[UUID, Provider],
  models: Map[UUID, Model],
  requests: Map[UUID, AIRequest]
)

Ref[Store]
```

Avec un unique `Ref`, la vérification de l'existence du projet et du modèle, le contrôle de doublon et l'insertion se font dans le même `Ref.modify`. Elles sont donc atomiques entre elles. Avec plusieurs `Ref` séparés, cette atomicité serait perdue. Les implémentations en mémoire de chaque repository partagent ce même `Ref[Store]`.

Les opérations de modification doivent utiliser `Ref.modify` ou `Ref.update`.

Cette implémentation est utilisée pour :

- les tests unitaires ;
- les tests de concurrence ;
- la démonstration des concepts de programmation fonctionnelle ;
- le mode d'exécution en mémoire (`STORAGE=memory`), qui permet de lancer l'API avec `sbt run` sans Docker.

### PostgresAIRequestRepository

Utilise PostgreSQL pour conserver durablement les consommations.

Cette implémentation est utilisée par défaut avec Docker Compose (`STORAGE=postgres`).

Les deux implémentations doivent respecter le même contrat fonctionnel.

Elles ne doivent pas être utilisées simultanément comme deux sources de vérité. Le choix est fait une seule fois au démarrage, dans `Main`, en sélectionnant le `ZLayer` correspondant.

---

# 9. Modèle de données

## 9.1. Table projects

| Colonne | Type PostgreSQL | Contraintes |
|---|---|---|
| id | UUID | Clé primaire |
| name | VARCHAR(100) | Non nul |
| slug | VARCHAR(100) | Unique, non nul |
| description | TEXT | Facultatif |
| local_path | TEXT | Facultatif, unique |
| created_at | TIMESTAMPTZ | Non nul |

## 9.2. Table providers

| Colonne | Type PostgreSQL | Contraintes |
|---|---|---|
| id | UUID | Clé primaire |
| name | VARCHAR(100) | Non nul |
| slug | VARCHAR(100) | Unique, non nul |
| created_at | TIMESTAMPTZ | Non nul |

Aucune clé API ne doit être stockée dans cette table.

## 9.3. Table models

| Colonne | Type PostgreSQL | Contraintes |
|---|---|---|
| id | UUID | Clé primaire |
| provider_id | UUID | Clé étrangère |
| name | VARCHAR(150) | Non nul |
| model_identifier | VARCHAR(200) | Non nul |
| input_price_per_million | NUMERIC(18,8) | Positif, nul ou inconnu |
| output_price_per_million | NUMERIC(18,8) | Positif, nul ou inconnu |
| cache_read_price_per_million | NUMERIC(18,8) | Positif, nul ou inconnu |
| cache_write_price_per_million | NUMERIC(18,8) | Positif, nul ou inconnu |
| created_at | TIMESTAMPTZ | Non nul |
| updated_at | TIMESTAMPTZ | Non nul |

Une contrainte d'unicité doit exister sur le couple `provider_id`, `model_identifier`.

Une contrainte `CHECK` garantit que `input_price_per_million` et `output_price_per_million` sont soit tous deux renseignés, soit tous deux nuls. Les prix de cache ne peuvent être renseignés que si la tarification de base l'est.

## 9.4. Table ai_requests

| Colonne | Type PostgreSQL | Contraintes |
|---|---|---|
| id | UUID | Clé primaire |
| project_id | UUID | Clé étrangère |
| model_id | UUID | Clé étrangère |
| input_tokens | BIGINT | Positif, nul ou inconnu |
| output_tokens | BIGINT | Positif, nul ou inconnu |
| cache_read_tokens | BIGINT | Positif, nul ou inconnu |
| cache_write_tokens | BIGINT | Positif, nul ou inconnu |
| input_price_snapshot | NUMERIC(18,8) | Facultatif |
| output_price_snapshot | NUMERIC(18,8) | Facultatif |
| cache_read_price_snapshot | NUMERIC(18,8) | Facultatif |
| cache_write_price_snapshot | NUMERIC(18,8) | Facultatif |
| cost_usd | NUMERIC(30,12) | Positif, nul ou inconnu |
| latency_ms | BIGINT | Positif, nul ou inconnu |
| status | VARCHAR(20) | Non nul, `CHECK` sur les valeurs autorisées |
| source | VARCHAR(20) | Non nul, `CHECK` sur les valeurs autorisées |
| occurred_at | TIMESTAMPTZ | Non nul |
| created_at | TIMESTAMPTZ | Non nul |
| updated_at | TIMESTAMPTZ | Non nul |
| version | BIGINT | Non nul, initialisé à 1 |

**Écart d'implémentation validé :** la migration utilise `NUMERIC(35,12)` pour `cost_usd` au lieu de `NUMERIC(30,12)`. Avec un total de tokens borné par `Long.MaxValue` et un tarif par million inférieur à 10 milliards de dollars, le coût peut atteindre 23 chiffres avant la virgule. Les 12 décimales, l'arrondi et le contrat JSON ne changent pas.

La table ne stocke pas directement le total des tokens, car celui-ci peut être calculé en additionnant les quatre compteurs.

Elle ne contient pas non plus de clé étrangère vers le fournisseur, puisque celui-ci est accessible via le modèle.

## 9.5. Relations

- Un projet possède plusieurs consommations.
- Un fournisseur possède plusieurs modèles.
- Un modèle possède plusieurs consommations.
- Une consommation appartient à un seul projet.
- Une consommation concerne un seul modèle.

## 9.6. Index

Créer au minimum les index suivants :

- `ai_requests(occurred_at)`
- `ai_requests(project_id, occurred_at)`
- `ai_requests(model_id, occurred_at)`
- `models(provider_id)`

Les index doivent être justifiés par les filtres effectivement utilisés.

## 9.7. Intégrité

La base de données doit garantir :

- l'unicité des identifiants ;
- l'intégrité des relations ;
- la validité des valeurs numériques ;
- la cohérence des statuts ;
- la non-nullité des champs obligatoires ;
- la présence simultanée ou l'absence simultanée des quatre compteurs de tokens (les compteurs de cache valent 0 lorsque l'usage est connu sans cache) ;
- la présence simultanée ou l'absence simultanée des prix d'entrée et de sortie, dans `models` comme dans les copies conservées dans `ai_requests`.

Les validations Scala et PostgreSQL sont complémentaires.

Les clés étrangères doivent empêcher la suppression accidentelle d'un projet ou modèle possédant un historique.

---

# 10. Modèle métier Scala

Les modèles suivants constituent une proposition de référence. Leur implémentation peut être ajustée si nécessaire, à condition de respecter les comportements définis.

```scala
enum RequestStatus:
  case Success, Error

enum RequestSource:
  case Manual, External, Demo, Playground, ClaudeCode, Codex

/** Les quatre compteurs sont disjoints (voir FR-04, Normalisation). */
final case class TokenUsage(
  inputTokens: Long,
  outputTokens: Long,
  cacheReadTokens: Long,
  cacheWriteTokens: Long
):
  def total: Long = inputTokens + outputTokens + cacheReadTokens + cacheWriteTokens

final case class ModelPricing(
  inputPricePerMillion: BigDecimal,
  outputPricePerMillion: BigDecimal,
  cacheReadPricePerMillion: Option[BigDecimal],
  cacheWritePricePerMillion: Option[BigDecimal]
)

final case class AIRequest(
  id: UUID,
  projectId: UUID,
  modelId: UUID,
  usage: Option[TokenUsage],
  pricing: Option[ModelPricing],
  costUsd: Option[BigDecimal],
  latencyMs: Option[Long],
  status: RequestStatus,
  source: RequestSource,
  occurredAt: Instant,
  createdAt: Instant,
  updatedAt: Instant,
  version: Long
)
```

Les représentations métier, HTTP et PostgreSQL peuvent être distinctes lorsque cela facilite la validation et la persistance.

Les conversions doivent être explicites et centralisées.

Les valeurs nulles provenant de PostgreSQL doivent être représentées par `Option` dans le domaine Scala.

La signature du calcul de coût est la suivante :

```scala
def computeCost(
  usage: Option[TokenUsage],
  pricing: Option[ModelPricing]
): Option[BigDecimal]
```

Elle retourne `None` dans tous les cas où le coût est inconnu (FR-05).

L'import travaille sur une représentation intermédiaire, indépendante du stockage :

```scala
final case class ImportedUsage(
  tool: RequestSource,        // ClaudeCode ou Codex
  dedupKey: String,           // sert à calculer l'UUID v5
  providerSlug: String,       // "anthropic" ou "openai"
  modelIdentifier: String,
  projectPath: String,
  usage: TokenUsage,          // déjà normalisé
  isError: Boolean,
  occurredAt: Instant
)
```

---

# 11. Contrat de l'API REST

## 11.1. Généralités

Adresse locale du backend :

`http://localhost:8080`

Préfixe de l'API :

`/api/v1`

Format principal :

`application/json`

Les dates sont représentées au format ISO 8601.

Les identifiants utilisent le format UUID.

Les montants décimaux sont sérialisés sous forme de chaînes afin de préserver leur précision.

## 11.2. Endpoints des consommations

| Méthode | Endpoint | Description |
|---|---|---|
| POST | `/api/v1/requests` | Créer une consommation |
| GET | `/api/v1/requests` | Lister les consommations |
| GET | `/api/v1/requests/{id}` | Consulter une consommation |
| PUT | `/api/v1/requests/{id}` | Modifier une consommation |
| DELETE | `/api/v1/requests/{id}` | Supprimer une consommation |
| GET | `/api/v1/requests/export/csv` | Exporter les consommations |

## 11.3. Création d'une consommation

`POST /api/v1/requests`

Exemple de corps JSON :

```json
{
  "id": "70deab68-fb61-4c8f-a01a-6120e57bdd06",
  "projectId": "c0de9b16-9755-488b-ae50-284d26d3af18",
  "modelId": "79891c37-46d8-4589-b7ce-f95a8382d124",
  "inputTokens": 1200,
  "outputTokens": 350,
  "latencyMs": 842,
  "status": "SUCCESS",
  "source": "EXTERNAL",
  "occurredAt": "2026-12-04T10:30:00Z"
}
```

Forme alternative, plus pratique pour une application externe qui connaît le nom du modèle mais pas son UUID :

```json
{
  "projectId": "c0de9b16-9755-488b-ae50-284d26d3af18",
  "provider": "anthropic",
  "model": "claude-opus-5-5",
  "inputTokens": 1200,
  "outputTokens": 350,
  "cacheReadTokens": 8000,
  "cacheWriteTokens": 0,
  "status": "SUCCESS",
  "source": "EXTERNAL",
  "occurredAt": "2026-12-04T10:30:00Z"
}
```

Sur l'API publique, un couple (`provider`, `model`) inconnu retourne `404 MODEL_NOT_FOUND` : la création automatique de modèles est réservée à l'import local.

`cacheReadTokens`, `cacheWriteTokens` et `latencyMs` sont facultatifs.

L'identifiant de la consommation peut être fourni par le client ou généré par le serveur.

L'acceptation d'un identifiant fourni par le client permet aux applications externes d'éviter l'enregistrement accidentel de doublons.

Les identifiants de projet et de modèle doivent correspondre à des données existantes.

### Réponse attendue

Code HTTP : `201 Created`.

Exemple :

```json
{
  "id": "70deab68-fb61-4c8f-a01a-6120e57bdd06",
  "projectId": "c0de9b16-9755-488b-ae50-284d26d3af18",
  "modelId": "79891c37-46d8-4589-b7ce-f95a8382d124",
  "usage": {
    "inputTokens": 1200,
    "outputTokens": 350,
    "cacheReadTokens": 0,
    "cacheWriteTokens": 0,
    "totalTokens": 1550
  },
  "pricing": {
    "inputPricePerMillion": "2",
    "outputPricePerMillion": "8",
    "cacheReadPricePerMillion": null,
    "cacheWritePricePerMillion": null
  },
  "costUsd": "0.005200000000",
  "latencyMs": 842,
  "status": "SUCCESS",
  "source": "EXTERNAL",
  "occurredAt": "2026-12-04T10:30:00Z",
  "version": 1
}
```

Les tarifs et le coût de cet exemple sont fictifs. `usage` regroupe les compteurs et `pricing` les tarifs appliqués à la consommation ; chacun vaut `null` lorsqu'il est inconnu. La réponse contient aussi les noms du projet, du modèle et du fournisseur, ainsi que `createdAt` et `updatedAt`.

## 11.4. Liste des consommations

`GET /api/v1/requests`

### Paramètres

| Paramètre | Description |
|---|---|
| page | Numéro de page, à partir de 1 |
| limit | Nombre de résultats, maximum 100 |
| projectId | Filtre projet |
| providerId | Filtre fournisseur |
| modelId | Filtre modèle |
| status | Filtre statut |
| source | Filtre source |
| from | Début inclus de la période |
| to | Fin exclue de la période |
| sort | Champ de tri |
| order | Ordre ascendant ou descendant |

La pagination par défaut retourne vingt résultats.

Le tri par défaut utilise la date de consommation décroissante, puis l'identifiant pour départager les égalités.

### Réponse

```json
{
  "data": [],
  "pagination": {
    "page": 1,
    "limit": 20,
    "total": 0,
    "totalPages": 0
  }
}
```

Les filtres temporels doivent utiliser un intervalle dont la borne de début est incluse et la borne de fin exclue.

Le total et la page sont obtenus par **une seule** requête SQL (`count(*) OVER ()`), afin qu'une insertion concurrente ne rende pas le total incohérent avec la page retournée.

## 11.5. Modification

`PUT /api/v1/requests/{id}`

La modification doit recevoir l'ensemble des champs métier modifiables ainsi que `expectedVersion`.

Le serveur doit :

1. Vérifier l'existence de la consommation.
2. Vérifier la version attendue.
3. Valider les nouvelles données.
4. Recalculer le coût.
5. Enregistrer les modifications.
6. Incrémenter la version.
7. Retourner la consommation mise à jour.

L'identifiant, la date de création et la source initiale ne sont pas modifiables.

Si la version attendue ne correspond plus à la version enregistrée, le serveur retourne `409 Conflict`.

## 11.6. Suppression

`DELETE /api/v1/requests/{id}?expectedVersion=1`

La suppression doit vérifier l'existence de la consommation et sa version.

Une suppression réussie retourne `204 No Content`.

Une consommation inexistante retourne `404 Not Found`.

Une version obsolète retourne `409 Conflict`.

Une modification ou une suppression qui porte sur une consommation déjà supprimée retourne `404 Not Found`, même si la version attendue correspondait à la version supprimée.

## 11.7. Endpoints des statistiques

| Méthode | Endpoint | Description |
|---|---|---|
| GET | `/api/v1/stats` | Ensemble des statistiques du dashboard |
| GET | `/api/v1/stats/top` | Classement Top N |
| GET | `/api/v1/stats/projects` | Statistiques agrégées par projet |

L'endpoint principal doit retourner, à partir d'un ensemble cohérent de consommations :

- indicateurs globaux ;
- séries temporelles ;
- répartition par fournisseur ;
- répartition par modèle ;
- répartition par projet ;
- couverture des données.

### Exemple de résumé

```json
{
  "requestCount": 3,
  "requestsWithUsage": 2,
  "requestsWithCost": 2,
  "requestsWithLatency": 3,
  "inputTokens": 3000,
  "outputTokens": 500,
  "cacheReadTokens": 0,
  "cacheWriteTokens": 0,
  "totalTokens": 3500,
  "knownCostUsd": "0.010000000000",
  "averageLatencyMs": 400,
  "successfulRequests": 2,
  "failedRequests": 1,
  "successRatePercent": 66.67
}
```

### Endpoint Top N

Exemple :

`GET /api/v1/stats/top?metric=averageLatency&n=5`

Métriques autorisées :

- `totalTokens`
- `totalCost`
- `requestCount`
- `averageLatency`

Les endpoints statistiques acceptent les mêmes filtres métier que l'historique, à l'exception de la pagination.

## 11.8. Endpoints de configuration

| Méthode | Endpoint | Description |
|---|---|---|
| GET | `/api/v1/projects` | Lister les projets |
| POST | `/api/v1/projects` | Créer un projet |
| GET | `/api/v1/providers` | Lister les fournisseurs |
| GET | `/api/v1/models` | Lister les modèles |
| POST | `/api/v1/models` | Ajouter un modèle |
| PATCH | `/api/v1/models/{id}/pricing` | Modifier les tarifs, y compris ceux du cache |

## 11.8 bis. Endpoints d'import (P1)

| Méthode | Endpoint | Description |
|---|---|---|
| POST | `/api/v1/imports/local` | Lancer un import des sessions locales et retourner le rapport (`200`), ou `409` si un import est déjà en cours |
| GET | `/api/v1/imports/local/status` | État courant : en cours ou non, dernier rapport, sources détectées |

L'import est exécuté de manière synchrone dans la requête HTTP. Pour un historique typique de quelques dizaines de milliers de lignes, il dure quelques secondes. Un import asynchrone avec suivi de progression n'est pas nécessaire pour le MVP.

## 11.9. Endpoints complémentaires

| Méthode | Endpoint | Priorité |
|---|---|---|
| GET | `/health` | P0 |
| GET | `/health/ready` | P0 |
| POST | `/api/v1/playground/chat` | P1 |
| GET | `/openapi.json` | P1 |
| GET | `/docs` | P1 |

`/health` indique si le processus backend est en fonctionnement.

`/health/ready` vérifie également que la base de données est accessible et que les migrations nécessaires ont été appliquées.

---

# 12. Gestion des erreurs

## 12.1. Format standardisé

Toutes les erreurs de l'API doivent respecter un format cohérent.

```json
{
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Input tokens must be positive or zero",
    "details": {
      "field": "inputTokens"
    }
  }
}
```

## 12.2. Codes HTTP

| Code | Signification |
|---|---|
| 200 | Opération réussie |
| 201 | Ressource créée |
| 204 | Ressource supprimée |
| 400 | Requête mal formée ou données invalides |
| 404 | Ressource inexistante |
| 409 | Doublon ou conflit de version |
| 413 | Corps de requête trop volumineux |
| 422 | Limite fonctionnelle dépassée |
| 500 | Erreur interne inattendue |
| 502 | Erreur du fournisseur IA |
| 503 | Service ou base de données indisponible |
| 504 | Délai d'attente fournisseur dépassé |

Les codes liés aux fournisseurs IA concernent le Playground optionnel.

## 12.3. Erreurs métier

Les erreurs attendues doivent être représentées par des types Scala explicites.

Exemples :

- `ValidationError`
- `ProjectNotFound`
- `ModelNotFound`
- `RequestNotFound`
- `DuplicateRequest`
- `VersionConflict`
- `ImportAlreadyRunning`
- `DatabaseUnavailable`
- `AnalyticsLimitExceeded`
- `ProviderError`

Les exceptions inattendues ne doivent pas être exposées directement au client.

---

# 13. Gestion de la concurrence

## 13.1. Objectif

La gestion de la concurrence constitue l'un des points les plus importants du projet.

TokenScope doit pouvoir recevoir plusieurs requêtes simultanément sans :

- perdre des données ;
- créer de doublons involontaires ;
- écraser silencieusement des modifications ;
- corrompre son état interne ;
- produire des statistiques incohérentes ;
- bloquer inutilement l'ensemble du serveur.

## 13.2. Gestion concurrente en mémoire

Le repository en mémoire doit utiliser des Map immutables encapsulées dans un unique Ref ZIO (section 8.5).

```scala
Ref[Store]  // Store contient Map[UUID, AIRequest], Map[UUID, Project], etc.
```

Le comportement suivant est interdit pour une modification concurrente :

```scala
for {
  current <- state.get
  updated = current.updated(id, request)
  _ <- state.set(updated)
} yield ()
```

Deux fibers pourraient lire le même état avant de le remplacer successivement.

Une modification atomique doit être privilégiée :

```scala
state.update(_.updated(id, request))
```

Pour une opération combinant vérification et modification, utiliser `Ref.modify`.

La validation de l'existence d'un identifiant, la vérification d'une version et la modification correspondante doivent appartenir à la même opération atomique.

Aucun effet externe ne doit être exécuté à l'intérieur de la fonction pure transmise à `Ref.modify`.

## 13.3. Gestion concurrente PostgreSQL

Le repository PostgreSQL doit s'appuyer sur :

- les transactions ;
- les contraintes d'unicité ;
- les clés primaires ;
- les clés étrangères ;
- les modifications conditionnelles ;
- un pool de connexions borné.

Une seule connexion PostgreSQL partagée manuellement par toutes les fibers ne doit pas être utilisée.

Les ressources doivent être acquises et libérées correctement.

## 13.4. Prévention des doublons

Une application externe peut fournir un UUID stable pour chaque consommation.

Si plusieurs requêtes concurrentes tentent d'enregistrer la même consommation :

- une seule insertion doit réussir ;
- les suivantes doivent être rejetées avec un conflit ;
- une seule ligne doit exister dans la base.

La vérification ne doit pas reposer uniquement sur un SELECT effectué avant l'INSERT.

La contrainte d'unicité de PostgreSQL doit également garantir l'invariant.

Cette stratégie empêche les doublons tant que les clients réutilisent le même identifiant lors d'une nouvelle tentative.

## 13.5. Verrouillage optimiste

Chaque consommation possède un champ `version`.

Lors d'une modification :

```sql
UPDATE ai_requests
SET
  latency_ms = ?,
  version = version + 1
WHERE id = ?
  AND version = ?;
```

L'ensemble des autres champs concernés doit être mis à jour dans la même opération.

Si deux utilisateurs ou clients tentent de modifier simultanément la même version, une seule modification doit réussir.

La seconde doit recevoir une erreur de conflit.

Une approche équivalente reposant sur une transaction et un verrouillage de ligne est acceptable si elle garantit le même comportement.

## 13.6. Cohérence des statistiques

Les statistiques d'une réponse doivent être calculées à partir d'un ensemble cohérent de consommations.

Pour le MVP :

1. Récupérer les consommations correspondant aux filtres dans une lecture cohérente.
2. Construire une collection immutable.
3. Calculer les indicateurs avec des fonctions pures.
4. Retourner l'ensemble des résultats.

Il ne faut pas effectuer plusieurs lectures indépendantes susceptibles de produire des totaux contradictoires pendant des insertions concurrentes.

Si plusieurs requêtes SQL sont nécessaires pour construire un même ensemble statistique, utiliser une stratégie transactionnelle offrant une vue stable des données (`REPEATABLE READ`). En PostgreSQL, une requête unique voit toujours un instantané cohérent, même avec le niveau `READ COMMITTED` par défaut. En mémoire, un unique `ref.get` fournit cet instantané.

La limite initiale de traitement en mémoire peut être fixée à 100 000 consommations par analyse. Au-delà, le backend doit retourner une erreur explicite invitant à réduire la période, sans tronquer silencieusement les résultats.

Le dépassement est détecté dans la même lecture, en demandant au plus 100 001 lignes (`LIMIT 100001`) : si 100 001 lignes sont retournées, la limite est dépassée. On évite ainsi un `COUNT` préalable suivi d'une seconde lecture, qui pourraient se contredire.

## 13.6 bis. Concurrence de l'import local

- **Un seul import à la fois.** Un `Semaphore` ZIO à un permis (`tryWithPermit`) protège l'import. Une seconde demande reçoit immédiatement `ImportAlreadyRunning` au lieu d'attendre.
- **Analyse parallèle bornée.** Les fichiers sont analysés en parallèle avec `ZIO.foreachPar(...).withParallelism(n)`. Chaque fichier est lu en streaming ligne à ligne (ZIO Streams), pour ne jamais charger un fichier entier en mémoire.
- **Insertion par lots idempotente.** Les consommations sont insérées par lots, avec `INSERT ... ON CONFLICT (id) DO NOTHING` en PostgreSQL et un `Ref.modify` unique par lot en mémoire. Le nombre de lignes réellement insérées permet de calculer les doublons.
- **Création concurrente de projets et de modèles.** `findOrCreate` s'appuie sur `INSERT ... ON CONFLICT DO NOTHING` suivi d'un `SELECT` (PostgreSQL), ou sur un `Ref.modify` (mémoire). Deux fibers qui découvrent le même dossier obtiennent le même projet.
- **État incrémental.** Les dates de modification et tailles des fichiers déjà traités sont stockées dans un `Ref[Map[Path, FileFingerprint]]`, mis à jour uniquement après l'insertion réussie du fichier correspondant. Un import interrompu ne marque donc jamais un fichier comme traité.
- **Fiber périodique.** Si `IMPORT_INTERVAL` est défini, un fiber lancé au démarrage exécute l'import selon `Schedule.spaced`. Il est interrompu proprement à l'arrêt de l'application (fiber rattaché au scope de l'application). Une erreur d'import est journalisée et n'arrête pas le fiber.

## 13.7. Gestion des opérations bloquantes

Les opérations JDBC sont potentiellement bloquantes.

Le projet doit utiliser l'intégration ZIO appropriée ou isoler explicitement les appels bloquants lorsque du JDBC direct est utilisé.

Les opérations réseau externes doivent posséder un délai d'attente.

Aucune transaction PostgreSQL ne doit rester ouverte pendant un appel à un fournisseur IA.

## 13.8. Tests de concurrence attendus

### Test A — Insertions concurrentes en mémoire

- Lancer 1 000 insertions avec des identifiants distincts.
- Attendre la fin de toutes les fibers.
- Vérifier que 1 000 consommations existent.
- Vérifier l'unicité des identifiants.

### Test B — Insertions concurrentes PostgreSQL

- Lancer 1 000 insertions, avec un parallélisme borné.
- Vérifier l'absence de perte de données.
- Vérifier la persistance de toutes les consommations.

### Test C — Doublons concurrents

- Lancer 100 insertions avec le même UUID.
- Vérifier qu'une seule réussit.
- Vérifier que 99 opérations retournent un conflit.
- Vérifier qu'une seule ligne existe.

### Test D — Modifications concurrentes

- Créer une consommation avec la version 1.
- Lancer plusieurs modifications avec la même version attendue.
- Vérifier qu'une seule réussit.
- Vérifier que la version finale vaut 2.

### Test E — Statistiques concurrentes

- Effectuer des insertions et des lectures statistiques en parallèle.
- Vérifier la cohérence interne de chaque réponse.
- Vérifier les statistiques finales après la fin des insertions.

### Test F — Suppression et modification concurrentes

- Lancer une suppression et une modification sur la même version.
- Vérifier qu'exactement une des deux opérations réussit.
- Si la suppression gagne : la modification retourne `RequestNotFound` et la consommation n'existe plus.
- Si la modification gagne : la suppression retourne `VersionConflict` et la consommation existe en version 2.
- Vérifier qu'aucune consommation supprimée n'est recréée involontairement.

### Test G — Imports concurrents (P1)

- Lancer deux imports simultanés sur le même jeu de fichiers de test.
- Vérifier que l'un réussit et que l'autre retourne `ImportAlreadyRunning`.
- Relancer l'import après la fin du premier.
- Vérifier que le nombre de consommations est identique et qu'aucun doublon n'a été créé.

### Test H — Création concurrente de projets à l'import (P1)

- Lancer 50 appels concurrents à `findOrCreateProjectByPath` avec le même chemin.
- Vérifier qu'un seul projet existe et que tous les appels retournent le même UUID.

### Cohérence interne d'une réponse statistique (test E)

Une réponse est cohérente si :

- `successfulRequests + failedRequests = requestCount` ;
- `totalTokens = inputTokens + outputTokens + cacheReadTokens + cacheWriteTokens` ;
- `requestsWithUsage ≤ requestCount` et `requestsWithCost ≤ requestsWithUsage`.

Les tests ne doivent pas dépendre de temporisations arbitraires. Utiliser les primitives de coordination de ZIO lorsque la synchronisation des opérations est nécessaire.

---

# 14. Exigences non fonctionnelles

## 14.1. Performance

Objectifs indicatifs pour une machine de développement locale :

| Opération | Objectif |
|---|---|
| Consultation d'une consommation | Moins de 200 ms |
| Enregistrement d'une consommation | Moins de 300 ms |
| Dashboard sur 10 000 consommations | Moins d'une seconde |
| Export CSV de 10 000 lignes | Moins de cinq secondes |

Ces valeurs sont des objectifs à mesurer et non des performances déjà garanties.

Le projet doit privilégier la correction fonctionnelle avant toute optimisation avancée.

## 14.2. Sécurité

Bien que locale, l'application doit respecter des principes élémentaires de sécurité.

- Ne jamais committer de clé API.
- Ne jamais exposer de clé API au frontend.
- Utiliser des variables d'environnement.
- Fournir un fichier `.env.example`.
- Valider les entrées.
- Utiliser des requêtes SQL paramétrées.
- Limiter la taille des corps de requêtes.
- Ne pas exposer les traces d'erreur internes.
- Restreindre les origines HTTP autorisées.
- Ne pas enregistrer les prompts ni les réponses IA dans les logs.
- Monter les dossiers `~/.claude` et `~/.codex` en lecture seule (`:ro`) et ne lire que les sous-dossiers de journaux de session.
- Ne jamais lire les fichiers d'authentification de ces outils.
- Ne jamais stocker ni journaliser le contenu des conversations importées.
- Ne pas publier PostgreSQL sur le réseau par défaut.
- Exposer les ports locaux uniquement sur l'interface loopback de la machine hôte.

L'authentification de l'application est volontairement simple (mots de passe comparés en clair, sessions en mémoire, pas de HTTPS intégré) : l'application ne doit pas être exposée publiquement sans ajouter des protections adaptées.

## 14.3. Fiabilité

- Les données doivent persister après un redémarrage.
- Les migrations doivent pouvoir être relancées sans corrompre le schéma.
- Les conflits de concurrence doivent être identifiés.
- Une erreur de base de données ne doit pas entraîner une perte de cohérence.
- L'application doit signaler clairement l'indisponibilité des services.

## 14.4. Maintenabilité

- Nommage explicite.
- Fonctions courtes et cohérentes.
- Responsabilités clairement séparées.
- Absence de duplication inutile.
- Configuration externalisée.
- Types métier explicites.
- Éviter les variables mutables dans la logique métier.
- Utiliser les abstractions uniquement lorsqu'elles répondent à un besoin réel.

## 14.5. Commentaires

Les commentaires doivent principalement expliquer :

- les choix d'architecture ;
- les invariants métier ;
- les traitements concurrents ;
- les opérations atomiques ;
- les règles de calcul des coûts ;
- les comportements non évidents.

Il n'est pas nécessaire de commenter chaque ligne ni les tests dont le nom décrit clairement le comportement.

## 14.6. Compatibilité

Le projet doit être installable sur :

- macOS ;
- Linux ;
- Windows avec Docker Desktop ou environnement compatible.

Les images Docker doivent, dans la mesure du possible, être compatibles avec les architectures ARM64 et AMD64.

---

# 15. Infrastructure et installation

## 15.1. Docker Compose

Le fichier `docker-compose.yml` doit définir trois services.

### Service database

- Image PostgreSQL avec version fixée.
- Base de données `tokenscope`.
- Volume persistant.
- Health check.
- Connexion accessible depuis le réseau Docker interne.

### Service backend

- Application Scala compilée.
- Connexion au service database.
- Application automatique des migrations.
- Port interne 8080.
- Health check.
- Montages en lecture seule des journaux locaux (P1) :

```yaml
volumes:
  - ${HOST_CLAUDE_DIR:-~/.claude}/projects:/data/claude/projects:ro
  - ${HOST_CODEX_DIR:-~/.codex}/sessions:/data/codex/sessions:ro
environment:
  CLAUDE_HOME: /data/claude
  CODEX_HOME: /data/codex
```

`HOST_CLAUDE_DIR` et `HOST_CODEX_DIR` désignent les dossiers sur la machine hôte ; `CLAUDE_HOME` et `CODEX_HOME` désignent les chemins vus par le backend. Sous Windows, l'utilisateur renseigne `HOST_CLAUDE_DIR` et `HOST_CODEX_DIR` dans `.env` avec le chemin de son profil (par exemple `C:/Users/<nom>/.claude`).

Si l'un des dossiers sources n'existe pas sur l'hôte, Docker le crée vide. Le backend signale alors cette source comme vide, sans erreur.

Seuls les sous-dossiers de sessions sont montés : les fichiers d'authentification restent hors du conteneur.

### Service frontend

- Application React compilée.
- Serveur statique léger.
- Port local 3000.
- Proxy HTTP vers le backend pour les routes `/api`.

Le proxy permet d'éviter une configuration CORS complexe lors de l'utilisation du frontend.

## 15.2. Commande de lancement

Après clonage du dépôt et configuration éventuelle :

```bash
docker compose up --build
```

Cette commande doit être suffisante pour démarrer la version standard du projet.

### Lancement sans Docker

```bash
cd backend
STORAGE=memory sbt run
```

Ce mode démarre l'API sur `http://localhost:8080`, avec Swagger, sans PostgreSQL. Le catalogue des fournisseurs est chargé en mémoire. L'import local lit directement `~/.claude` et `~/.codex`. Les données sont perdues à l'arrêt.

Le frontend peut alors être lancé avec `npm run dev` : le proxy Vite redirige `/api` vers `localhost:8080`.

| Service | Adresse |
|---|---|
| Frontend | `http://localhost:3000` |
| Backend | `http://localhost:8080` |
| Swagger, si implémenté | `http://localhost:8080/docs` |
| PostgreSQL | Réseau Docker interne |

## 15.3. Configuration

Exemple de variables d'environnement :

```env
POSTGRES_DB=tokenscope
POSTGRES_USER=tokenscope
POSTGRES_PASSWORD=tokenscope_local

DB_HOST=database
DB_PORT=5432
DB_POOL_SIZE=10

SERVER_PORT=8080
LOG_LEVEL=INFO

# memory | postgres
STORAGE=postgres

# Import des sessions locales (P1)
# Dossiers sur la machine hôte, montés par Docker Compose
HOST_CLAUDE_DIR=~/.claude
HOST_CODEX_DIR=~/.codex
# Chemins lus par le backend (exécution sans Docker : laisser vide = ~/.claude et ~/.codex)
CLAUDE_HOME=
CODEX_HOME=
# Vide = pas d'import périodique ; exemple : 5m
IMPORT_INTERVAL=

PLAYGROUND_ENABLED=false
OPENAI_API_KEY=
```

Ces valeurs correspondent à une configuration locale de démonstration et ne constituent pas une configuration de production sécurisée.

Le lancement standard ne doit nécessiter aucune clé API réelle.

## 15.4. Persistance

Les données PostgreSQL doivent être stockées dans un volume Docker nommé.

Un arrêt ou un redémarrage standard des conteneurs doit conserver les données.

Le README doit expliquer que la suppression volontaire du volume efface définitivement la base locale.

## 15.5. Migrations

Les migrations doivent être versionnées.

Exemple :

- `V1__create_tables.sql`
- `V2__create_indexes.sql`
- `V3__seed_provider_catalog.sql`

Les données de démonstration doivent être chargées par un script distinct afin de ne pas mélanger systématiquement données réelles et fictives.

---

# 16. Organisation du dépôt GitHub

L'organisation détaillée, le rôle de chaque dossier et les règles de dépendances entre couches sont décrits dans [architecture.md](./architecture.md), qui fait référence. Vue résumée :

```text
.
├── README.md
├── AGENTS.md, CLAUDE.md, Scala.md     règles de développement
├── docs/
│   ├── PRD.md
│   └── architecture.md
├── backend/
│   ├── build.sbt
│   ├── project/                       configuration de sbt
│   ├── src/main/scala/tokenscope/
│   │   ├── Main.scala                 assemblage des ZLayer
│   │   ├── domain/                    model, error, validation, pricing, analytics, ingest
│   │   ├── application/               repository (contrats), service
│   │   ├── infrastructure/            config, persistence/{memory,postgres}, ingest
│   │   └── api/                       <Ressource>Endpoints, dto, csv, ApiErrors, ApiDocs
│   ├── src/main/resources/db/migration/
│   ├── src/test/scala/tokenscope/     même arborescence que main/
│   ├── src/test/resources/fixtures/   journaux JSONL anonymisés
│   ├── integration-tests/             tests PostgreSQL (sbt it/test)
│   └── Dockerfile
├── frontend/
│   ├── src/
│   │   ├── app/                       routeur, layout, providers
│   │   ├── data/                      accès aux données (seul appelant du backend)
│   │   ├── features/                  dashboard, requests, imports
│   │   ├── components/                affichage réutilisable
│   │   └── lib/                       formatage d'affichage
│   ├── package.json
│   ├── vite.config.ts
│   └── Dockerfile
├── scripts/
│   └── seed-demo.sh
├── .github/workflows/ci.yml           (P1)
├── docker-compose.yml
├── .env.example
└── .gitignore
```

Cette structure constitue une organisation cible. Les dossiers inutilisés ne doivent pas être créés uniquement pour respecter l'arborescence.

---

# 17. Stratégie de tests

## 17.1. Tests unitaires

Les tests unitaires doivent porter en priorité sur la logique Scala.

### CostCalculator

- Calcul avec des tarifs normaux.
- Calcul avec zéro token.
- Calcul avec un modèle gratuit.
- Calcul avec tarifs inconnus.
- Calcul avec tokens inconnus.
- Précision décimale.
- Recalcul après modification.
- Conservation des tarifs historiques.
- Calcul avec tokens de cache et prix de cache connus.
- Tokens de cache présents avec prix de cache inconnu : coût inconnu.
- Tokens de cache à zéro avec prix de cache inconnu : coût connu.

### RequestValidator

- Requête valide.
- Nombre de tokens négatif.
- Latence négative.
- Latence absente acceptée.
- UUID invalide.
- Statut inconnu.
- Tokens partiellement renseignés.
- Tokens de cache sans usage de base.
- `modelId` et (`provider`, `model`) fournis simultanément, ou aucun des deux.
- Source `CLAUDE_CODE`, `CODEX`, `CLAUDE_TELEMETRY` ou `CODEX_TELEMETRY` refusée sur l'API publique.
- Date invalide.
- Projet inexistant.
- Modèle inexistant.

### Analyse des journaux (P1)

Les tests s'appuient sur des fichiers d'exemple anonymisés placés dans `test/resources/fixtures`, et ne lisent jamais le vrai `~/.claude`.

- Ligne Claude Code valide : usage, modèle, horodatage et `cwd` extraits.
- Ligne Claude Code d'un autre type (`user`, résumé, etc.) : ignorée.
- Plusieurs lignes portant le même `message.id` : une seule consommation.
- Événement Codex `token_count` : soustraction des tokens de cache aux tokens d'entrée.
- Événement Codex répété sans évolution du total cumulé : ignoré.
- Ligne JSON invalide ou tronquée : comptée comme invalide, sans interrompre l'analyse.
- Champ inattendu ajouté par une nouvelle version de l'outil : ignoré.
- UUID v5 : la même clé donne toujours le même UUID ; deux clés différentes donnent deux UUID différents.
- Aucun champ de contenu (`content`, `text`) n'est présent dans `ImportedUsage`.

### AnalyticsService

- Ensemble vide.
- Ensemble contenant une consommation.
- Plusieurs consommations.
- Calcul du total de tokens.
- Calcul du coût total.
- Calcul de la latence moyenne.
- Calcul du taux de réussite.
- Regroupement par modèle.
- Regroupement par fournisseur.
- Regroupement par projet.
- Tri des classements.
- Gestion des valeurs inconnues.
- Application des filtres temporels.

### CSVExporter

- Présence des en-têtes.
- Nombre de lignes.
- Échappement des virgules.
- Échappement des guillemets.
- Retours à la ligne.
- Protection contre les formules.
- Valeurs facultatives.

## 17.2. Jeu de référence analytique

Configurer un modèle fictif avec un tarif d'entrée de 2 $ et un tarif de sortie de 8 $ par million.

| Requête | Input | Output | Coût | Latence | Statut |
|---|---:|---:|---:|---:|---|
| A | 1 000 | 200 | 0,0036 $ | 200 ms | SUCCESS |
| B | 2 000 | 300 | 0,0064 $ | 400 ms | SUCCESS |
| C | Inconnu | Inconnu | Inconnu | 600 ms | ERROR |

Résultats attendus :

- 3 requêtes.
- 3 000 tokens d'entrée connus.
- 500 tokens de sortie connus.
- 3 500 tokens au total connus.
- 0,01 $ de coût connu.
- 400 ms de latence moyenne.
- 66,67 % de réussite.
- 2 requêtes avec métriques de consommation disponibles.

Ce jeu de données permet de vérifier objectivement les calculs.

## 17.3. Tests des repositories

Les deux implémentations doivent être évaluées sur des comportements communs :

- création ;
- consultation ;
- modification ;
- suppression ;
- filtrage ;
- détection des doublons ;
- gestion des versions ;
- cohérence après erreur.

Les tests de comportement sont écrits une seule fois, sous la forme d'une suite paramétrée par le `ZLayer` du repository, puis exécutés sur les deux implémentations.

Les tests PostgreSQL doivent utiliser une véritable instance PostgreSQL de test, démarrée par Testcontainers.

Une base H2 ne doit pas remplacer PostgreSQL pour les tests portant spécifiquement sur les transactions et la concurrence.

## 17.4. Tests de concurrence

Les tests définis dans la section 13 sont indispensables.

Ils doivent être isolés et reproductibles.

Une base ou un schéma de test distinct doit être utilisé pour ne pas modifier les données locales de l'utilisateur.

## 17.5. Tests d'intégration HTTP

Vérifier :

- les codes de réponse ;
- la sérialisation JSON ;
- la validation des paramètres ;
- la création et la consultation ;
- la modification ;
- la suppression ;
- les filtres ;
- l'export CSV ;
- les erreurs ;
- la disponibilité des endpoints de santé.

## 17.6. Tests frontend

Les tests frontend ne constituent pas le cœur de l'évaluation.

Au minimum, vérifier manuellement :

- affichage du dashboard ;
- chargement de données ;
- création d'une consommation ;
- modification ;
- suppression ;
- filtrage ;
- téléchargement CSV ;
- comportement lorsque le backend est indisponible.

Des tests automatisés React ou Playwright peuvent être ajoutés en bonus.

## 17.7. Exécution

Commande standard des tests Scala :

```bash
cd backend
sbt test
```

Cette commande exécute les tests unitaires, les tests de concurrence en mémoire et les tests d'analyse des journaux. Elle ne nécessite ni Docker, ni PostgreSQL, ni fournisseur IA externe.

Les tests nécessitant PostgreSQL sont placés dans un sous-projet sbt distinct et lancés séparément :

```bash
cd backend
sbt it/test   # nécessite Docker, pour Testcontainers
```

Le README doit préciser cette procédure.

## 17.8. Couverture

Il est souhaitable d'atteindre au moins 80 % de couverture sur la logique métier pure.

Cet objectif est secondaire par rapport à la couverture effective des comportements critiques.

Une couverture élevée ne remplace pas des tests de concurrence pertinents.

---

# 18. Documentation Swagger

**Priorité : P1**

La documentation OpenAPI doit décrire :

- les endpoints ;
- les paramètres ;
- les corps de requêtes ;
- les schémas de réponses ;
- les codes HTTP ;
- les erreurs possibles ;
- les exemples JSON.

Swagger UI doit être accessible localement.

L'enseignant doit pouvoir créer et consulter une consommation directement depuis Swagger.

La génération de la documentation à partir des descriptions d'endpoints ZIO HTTP est à privilégier afin de limiter les divergences entre le contrat et l'implémentation.

---

# 19. README attendu

Le README doit permettre à une personne ne connaissant pas le projet de l'installer, de le comprendre et de le tester.

## Structure obligatoire

1. Présentation de TokenScope.
2. Problématique résolue.
3. Fonctionnalités disponibles.
4. Captures du frontend.
5. Architecture technique.
6. Technologies utilisées.
7. Prérequis.
8. Installation.
9. Commandes de lancement.
10. Configuration.
11. Chargement des données de démonstration.
12. Import des sessions Claude Code et Codex : fonctionnement, données lues et non lues, configuration des volumes.
13. Utilisation de l'API.
14. Exemples de requêtes HTTP.
15. Exécution des tests.
16. Explication de la programmation fonctionnelle utilisée.
17. Explication de la gestion de la concurrence.
18. Choix de PostgreSQL et du repository en mémoire.
19. Limites connues.
20. Fonctionnalités non implémentées.
21. Perspectives d'évolution.

La partie expliquant la concurrence doit notamment présenter :

- le problème des accès concurrents ;
- le fonctionnement du Ref ZIO ;
- les opérations atomiques ;
- les contraintes PostgreSQL ;
- le verrouillage optimiste ;
- les tests réalisés.

Le README doit distinguer les fonctionnalités effectivement disponibles des fonctionnalités envisagées.

---

# 20. Démonstration du projet

Le projet doit pouvoir être présenté en quelques minutes avec le scénario suivant.

## Étape 1 — Lancement

Démarrer PostgreSQL, le backend et le frontend avec Docker Compose.

## Étape 2 — Visualisation

Ouvrir TokenScope dans le navigateur et présenter le dashboard.

## Étape 3 — Création d'une consommation

Créer une consommation depuis le frontend ou Swagger.

Montrer que :

- le backend valide les données ;
- le coût est automatiquement calculé ;
- les données sont stockées ;
- les statistiques sont mises à jour.

## Étape 4 — Analyse

Filtrer par projet et fournisseur.

Présenter le classement Top N des modèles.

## Étape 5 — Export

Exporter les données au format CSV.

## Étape 6 — Programmation fonctionnelle

Présenter :

- les modèles immutables ;
- les fonctions pures de calcul ;
- les opérations fonctionnelles sur les collections ;
- les interfaces des repositories ;
- les effets ZIO.

## Étape 7 — Concurrence

Exécuter les tests de concurrence.

Montrer qu'un grand nombre d'enregistrements simultanés ne provoque aucune perte de données.

Montrer également le rejet des doublons et des modifications concurrentes obsolètes.

## Étape 8 — Persistance

Redémarrer l'application et vérifier que les consommations existent toujours.

## Étape 9 — Import des sessions locales

Si cette fonctionnalité a été réalisée, cliquer sur Sync local sessions et montrer :

- la consommation réelle de Claude Code ou Codex apparaissant dans le dashboard ;
- la répartition entre tokens d'entrée, de sortie et de cache ;
- qu'un second import n'ajoute aucun doublon.

## Étape 10 — Playground

Si cette fonctionnalité a été réalisée, envoyer un prompt à un fournisseur simulé ou réel.

Montrer l'apparition de la consommation dans le dashboard.

---

# 21. Critères d'acceptation globaux

Le projet est considéré comme prêt pour le rendu si :

- [ ] Le dépôt GitHub ou GitLab contient l'ensemble du code.
- [ ] Olivier dispose des droits d'accès nécessaires.
- [ ] Le backend est développé en Scala.
- [ ] La logique métier est principalement fonctionnelle.
- [ ] Le serveur REST fonctionne.
- [ ] Les opérations CRUD sont disponibles.
- [ ] PostgreSQL est correctement intégré.
- [ ] Le repository en mémoire fonctionne.
- [ ] Le calcul des coûts est exact pour les jeux de référence.
- [ ] Les tarifs historiques sont conservés.
- [ ] Le dashboard affiche les données réellement retournées par l'API.
- [ ] Les filtres fonctionnent.
- [ ] Le classement Top N fonctionne.
- [ ] L'export CSV fonctionne.
- [ ] Les données persistent après redémarrage.
- [ ] Les entrées invalides sont rejetées.
- [ ] Les doublons sont correctement traités.
- [ ] Les modifications concurrentes ne provoquent pas d'écrasement silencieux.
- [ ] Les tests unitaires passent.
- [ ] Les tests de concurrence passent.
- [ ] Le code contient les commentaires nécessaires.
- [ ] Aucune clé API réelle n'est présente dans le dépôt.
- [ ] Le README est complet.
- [ ] Docker Compose permet une installation reproductible.
- [ ] `STORAGE=memory sbt run` démarre l'API sans Docker.
- [ ] `sbt test` passe sans Docker ni PostgreSQL.
- [ ] Le projet est utilisable sans abonnement ni clé API payante.

Si l'import local (P1) est livré :

- [ ] Un import réel sur la machine du développeur produit des données plausibles.
- [ ] Deux imports successifs ne créent aucun doublon.
- [ ] Aucun contenu de conversation n'est stocké.

Swagger, l'import local, le Playground et l'intégration continue constituent des compléments qui ne doivent être réalisés qu'après validation des exigences essentielles.

---

# 22. Planning de réalisation

## Vendredi 4 décembre — Backend et fondations

Objectif : disposer d'un backend Scala fonctionnel.

- Initialisation du monorepo.
- Configuration de Scala et sbt.
- Installation de ZIO.
- Configuration de ZIO HTTP (API `Endpoint`).
- Création des modèles métier, tokens de cache inclus.
- Développement des validations.
- Création du calculateur de coûts et de ses tests.
- Implémentation de `InMemoryStore` (`Ref[Store]`) et des tests de concurrence A, C, D et F en mémoire.
- Création des endpoints CRUD, utilisables en mode mémoire avec `sbt run`.
- Configuration PostgreSQL et migrations, si le temps le permet.

## Samedi 5 décembre — Fonctionnalités métier et frontend

Objectif : obtenir une première application utilisable.

- Repository PostgreSQL et tests Testcontainers (tests B, C et D).
- Gestion des projets.
- Gestion des modèles et tarifs.
- Développement du service analytique.
- Classement Top N.
- Export CSV.
- Swagger (quasi gratuit avec l'API `Endpoint`).
- Initialisation React, layout, Dashboard et page Requests.
- Connexion du frontend à l'API.

## Dimanche 6 décembre — Qualité et finalisation

Objectif : stabiliser l'ensemble du projet.

- Tests unitaires.
- Tests de concurrence.
- Tests PostgreSQL.
- Tests d'intégration HTTP.
- Correction des anomalies.
- Configuration Docker Compose.
- Données de démonstration.
- README.
- Commentaires.
- Import des sessions locales (FR-11), si le socle est terminé : d'abord l'analyse pure et ses tests sur fichiers d'exemple, puis la lecture des fichiers, l'endpoint et le bouton.
- Pages Projects et Settings, si le temps le permet.
- Playground simulé, en tout dernier.

## Lundi 7 décembre — Livraison

Objectif : rendre un projet reproductible et documenté.

- Vérifier un lancement depuis un dépôt fraîchement cloné.
- Exécuter l'ensemble des tests.
- Vérifier l'absence de secrets.
- Vérifier la persistance.
- Vérifier les exemples du README.
- Publier la version finale.
- Donner à Olivier les droits d'accès au dépôt avant la date limite.

Ce planning est une cible indicative. En cas de manque de temps, abandonner les fonctionnalités P1 avant de réduire la qualité du backend ou des tests.

---

# 23. Perspectives d'évolution

## Version 1.1 — Monitoring avancé

- Actualisation automatique.
- Comparaison entre périodes.
- Statistiques horaires.
- Latences P50, P95 et P99.
- Import CSV.
- Tarification du cache par durée (5 minutes et 1 heure).
- Rapports périodiques.

## Version 1.1 bis — Collecte étendue

### Import OpenCode (P2)

OpenCode conserve ses sessions dans une base SQLite : `$OPENCODE_DATA/opencode.db`, avec `OPENCODE_DATA` qui vaut `~/.local/share/opencode` par défaut.

- Table `message`, colonne `data` (JSON), lignes où `role = "assistant"`.
- Champs utilisés :

| Champ | Usage dans TokenScope |
|---|---|
| `id` (clé primaire de la ligne) | Clé de déduplication (UUID v5 de `opencode:<id>`) |
| `providerID`, `modelID` | Fournisseur et modèle, créés automatiquement s'ils sont inconnus |
| `tokens.input` | `inputTokens` |
| `tokens.output` et `tokens.reasoning` | `outputTokens`, après vérification de la convention d'OpenCode (raisonnement inclus ou non dans `output`) |
| `tokens.cache.read`, `tokens.cache.write` | `cacheReadTokens`, `cacheWriteTokens` |
| `time.created`, `time.completed` (millisecondes epoch) | `occurredAt` et **latence** (`completed − created`) : OpenCode est la seule source locale à la fournir |
| `path.cwd` | Projet |
| `error`, si présent | Statut `ERROR` |

Règles spécifiques :

- Un message sans `time.completed` (en cours ou interrompu) est ignoré : il sera importé lors d'une synchronisation ultérieure.
- Le champ `cost` calculé par OpenCode n'est pas repris. Le coût reste calculé par TokenScope à partir de ses propres tarifs, pour garantir des règles homogènes entre les sources. Ce champ peut servir de contrôle de cohérence dans les tests.
- Les `providerID` propres à OpenCode (par exemple `opencode-go`) sont des passerelles de revente. Ils sont importés comme fournisseurs à part entière, sans tenter de deviner le fournisseur d'origine.
- La lecture nécessite un pilote SQLite JDBC (`sqlite-jdbc`), une dépendance supplémentaire à justifier au moment de l'implémentation.
- La base est en mode WAL et peut être en cours d'écriture par OpenCode. Elle est ouverte en lecture seule (`mode=ro`). Si le montage Docker en lecture seule empêche l'accès aux fichiers `-wal` et `-shm`, le backend copie la base et ses fichiers WAL dans un dossier temporaire avant de la lire.
- Les conventions de comptage des tokens d'OpenCode varient selon le fournisseur sous-jacent. Elles doivent être vérifiées sur des données réelles et couvertes par des tests avant activation.

### Autres pistes

- Collecteur CLI (`tokenscope-collector`) réutilisant les fonctions d'analyse du domaine, pour alimenter un serveur TokenScope distant par `POST /api/v1/requests/batch`.
- Récepteur OpenTelemetry (OTLP/HTTP JSON) : Claude Code et Codex peuvent exporter leurs métriques de consommation au format OTel, ce qui fournirait la latence et le coût en temps réel.
- Import d'autres outils (Gemini CLI, Cursor, etc.).
- Persistance de l'état incrémental de l'import.

## Version 1.2 — Gestion des budgets

- Budget maximal par projet.
- Budget quotidien et mensuel.
- Alertes de dépassement.
- Suivi des dépenses par agent.
- Réservation concurrente de budget avant un appel.

## Version 2.0 — AI Gateway

Transformer TokenScope en véritable passerelle entre les applications et les fournisseurs IA.

Fonctionnalités envisagées :

- API unifiée ;
- compatibilité avec les formats courants d'API LLM ;
- routage automatique ;
- limitation du débit ;
- fallback ;
- gestion des quotas ;
- choix automatique du modèle en fonction du coût et de la latence.

## Version 3.0 — Observabilité des agents IA

- Gestion des agents.
- Suivi des sessions.
- Traces d'exécution.
- Analyse des appels aux outils.
- Détection des boucles d'agents.
- Budgets hiérarchiques.
- Visualisation des workflows multi-agents.
- SDK d'intégration pour différents langages.

Ces fonctionnalités sont hors du périmètre universitaire initial.

---

# 24. Principes directeurs du développement

Toute implémentation de TokenScope doit respecter les principes suivants :

1. Scala constitue le cœur du projet.
2. La programmation fonctionnelle doit être démontrée par des comportements concrets.
3. La concurrence doit être correctement traitée et testée.
4. La logique métier doit être indépendante de l'infrastructure.
5. Les fonctions pures doivent être privilégiées pour les calculs et les transformations.
6. Les données métier doivent être immutables.
7. PostgreSQL doit assurer une persistance fiable.
8. Le frontend doit rester simple et utile.
9. Les statistiques doivent être calculées sur des données cohérentes.
10. Les coûts doivent être calculés avec une précision décimale adaptée.
11. Les données inconnues ne doivent jamais être confondues avec des valeurs nulles au sens numérique.
12. Le projet doit fonctionner sans fournisseur IA payant.
13. L'installation doit être reproductible.
14. Les fonctionnalités non terminées doivent être explicitement documentées.
15. La simplicité doit toujours être privilégiée face à la surarchitecture.

---

# 25. Résultat final attendu

TokenScope doit être une véritable mini-application locale permettant à un développeur de centraliser, analyser et visualiser la consommation de ses modèles d'intelligence artificielle.

Le produit final doit combiner :

- une interface React moderne ;
- un backend fonctionnel en Scala ;
- une API REST documentée ;
- une base PostgreSQL persistante ;
- des calculs de consommation et de coûts ;
- des statistiques analytiques ;
- un historique complet ;
- une gestion rigoureuse de la concurrence ;
- une suite de tests reproductible ;
- une installation simplifiée avec Docker.

Le projet doit répondre aux exigences universitaires tout en constituant une base technique réutilisable pour de futurs développements dans le domaine de l'intelligence artificielle.

**TokenScope — Monitor your AI usage. Understand your costs. Stay in control.**
