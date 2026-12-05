Scala.md — Bonnes pratiques Scala pour IA Token Scope
Ce document complète [AGENTS.md](./AGENTS.md) et s'applique à tout le backend Scala. Il cible Scala 3 et, si la stack prévue est confirmée, ZIO et ZIO HTTP. Vérifier les versions, bibliothèques et conventions réellement présentes avant d'utiliser une API spécifique.

1. Objectifs
- Privilégier une programmation fonctionnelle, typée, expressive et maintenable.
- Rendre les règles métier déterministes, les effets visibles et les erreurs explicites.
- Appliquer les principes de AGENTS.md, notamment SOLID, faible couplage, injection de dépendances, interdiction des cycles et limite de 400 lignes par fichier maintenu manuellement.
- Ne pas confondre sophistication du langage et qualité : préférer la lisibilité à une abstraction difficile à comprendre.
2. Style Scala 3
- Respecter la syntaxe Scala 3 et les conventions existantes ; ne pas mélanger inutilement indentation significative et accolades.
- Utiliser camelCase pour valeurs et méthodes, PascalCase pour types et classes, et des noms métier explicites.
- Préférer val à var ; réserver la mutation aux cas justifiés, encapsulés et testés.
- Annoter explicitement les types de retour des fonctions publiques, services et contrats ; laisser l'inférence simplifier les expressions locales lorsqu'elle est claire.
- Préférer les expressions à l'accumulation d'instructions impératives. Éviter return non local, casts forcés, réflexions inutiles et conversions implicites opaques.
- Utiliser les imports explicites quand ils améliorent la compréhension ; éviter les imports inutilisés et les collisions de noms.
- Utiliser given, using et les extensions uniquement lorsque la relation ou le contrat justifie cette abstraction. Ne pas cacher des effets ou des dépendances métier derrière des implicites.
- Favoriser scalafmt et les règles de lint/analyse statique déjà configurées. Ne pas introduire une configuration parallèle sans nécessité.
3. Programmation fonctionnelle et immutabilité
3.1 Fonctions pures
- Une fonction pure produit le même résultat pour les mêmes arguments et ne modifie aucun état externe.
- Isoler les calculs de coûts, validations et transformations en fonctions pures lorsque possible.
- Passer explicitement les entrées nécessaires (tarifs, dates, compteurs) au lieu de lire un état global ou la date système au milieu d'un calcul.
- Séparer le cœur fonctionnel de la couche qui réalise les effets : HTTP, SQL, fichiers, horloge, réseau et logs.
- Composer les fonctions et effets plutôt que multiplier les états intermédiaires mutables.
3.2 Collections
- Utiliser les collections immuables par défaut (List, Vector, Map, Set, selon les usages).
- Privilégier map, flatMap, filter, collect, foldLeft et les compréhensions for lorsque cela améliore la lisibilité.
- Choisir une collection adaptée au coût des opérations ; éviter les parcours répétés et les transformations intermédiaires inutilement volumineuses.
- Utiliser des opérations totales et sûres : headOption, get, lift, fold, etc. Éviter head, tail, l'indexation non vérifiée et Option.get sans invariant démontré.
- Ne pas charger une table ou un flux de taille non bornée en mémoire pour effectuer un simple filtrage ou une agrégation.
4. Modélisation du domaine avec les types
- Utiliser des case class immuables pour les données structurées et les enum ou types algébriques fermés pour les variantes métier.
- Préférer Option[A] à null pour l'absence légitime d'une valeur ; distinguer explicitement absence, erreur et valeur zéro.
- Utiliser des types métier pour distinguer des valeurs de même représentation lorsque leur confusion présente un risque (identifiants, devises, quantités, tarifs).
- Envisager des opaque type, des constructeurs privés ou des factories validées pour garantir les invariants lorsque cela est utile.
- Éviter les primitives non contraintes, chaînes magiques et Map[String, Any] dans les contrats métier structurés.
- Privilégier les modèles qui rendent les états invalides impossibles ou difficiles à construire.
- Séparer les DTO HTTP et de persistance des types métier lorsque leurs contraintes ou leurs cycles d'évolution diffèrent. Ne pas dupliquer systématiquement tous les modèles sans raison.
- Utiliser des matchs exhaustifs sur les variantes métier ; éviter les branches par défaut qui masquent une variante non traitée.
5. Gestion explicite des erreurs
- Utiliser Either[Erreur, A] pour les calculs purs susceptibles d'échouer, Option[A] pour l'absence et le canal d'erreur de ZIO pour les effets faillibles si ZIO est utilisé.
- Modéliser les erreurs attendues par des types cohérents : validation, ressource introuvable, conflit, indisponibilité, erreur fournisseur ou persistance, selon le besoin.
- Ne pas utiliser une exception comme mécanisme normal de contrôle de flux métier.
- Encapsuler les exceptions des bibliothèques Java ou externes aux frontières et les traduire en erreurs appropriées sans perdre la cause utile au diagnostic.
- Éviter les captures trop larges, catch vide, .getOrElse remplaçant silencieusement une erreur par un résultat fictif et exceptions levées dans une fonction supposée pure.
- Ne pas mélanger des erreurs métier, des erreurs de transport et des détails techniques dans les mêmes contrats sans séparation explicite.
- Convertir les erreurs métier en statuts et réponses HTTP à la frontière HTTP, sans divulguer d'informations sensibles.
6. Effets et ZIO
Appliquer cette section si le projet utilise effectivement ZIO.
- Représenter les effets par ZIO[R, E, A] et les alias pertinents (Task, UIO, IO, RIO), avec un environnement et un canal d'erreur cohérents.
- Ne pas exécuter un effet lors de sa définition : conserver les valeurs ZIO descriptives et composer leur exécution.
- Encapsuler un appel synchrone faillible avec un constructeur d'effet approprié ; réserver les opérations bloquantes aux mécanismes dédiés (ZIO.attemptBlocking, ou équivalent adapté à l'API et à l'annulation).
- Ne jamais exécuter de requête SQL, d'appel HTTP ou d'opération de fichier bloquante sur le pool de calcul sans gestion adaptée.
- Utiliser map, flatMap, les compréhensions for et les combinators de manière lisible ; éviter les effets imbriqués accidentellement (ZIO[..., ZIO[...]]).
- Laisser l'exécution à la frontière applicative (ZIOAppDefault ou point d'entrée existant). Éviter les exécutions unsafe à l'intérieur des services et du domaine.
- Utiliser des ressources à durée de vie contrôlée (Scope, acquireRelease, couches scoped lorsque pertinent) pour libérer clients, connexions et autres ressources.
- Utiliser une concurrence structurée, des parallélismes bornés et des opérations d'interruption adaptées. Ne pas lancer de fibres détachées sans gestion explicite du cycle de vie.
- Éviter Thread.sleep, attente active, Await.result et exécution bloquante de Future dans les effets. Utiliser l'horloge et les primitives ZIO adaptées.
- Utiliser des timeouts et des politiques de retry bornées uniquement sur les opérations dont la répétition est sûre ; préserver les erreurs et l'annulation.
- Pour l'état partagé nécessaire, privilégier les primitives sûres adaptées (Ref, Semaphore, Queue, etc.). Ne pas introduire d'état mutable global non synchronisé.
- Garder les fonctions métier purement synchrones sans les envelopper artificiellement dans ZIO lorsqu'aucun effet n'est nécessaire.
7. Injection de dépendances et architecture fonctionnelle
- Déclarer explicitement les dépendances nécessaires aux services. Éviter un service universel contenant toutes les responsabilités de l'application.
- Définir les contrats à la frontière du domaine lorsque plusieurs implémentations ou un découplage infrastructure/métier le justifient.
- Favoriser l'injection par constructeur ou paramètres ; avec ZIO, utiliser ZLayer pour assembler les services aux points de composition.
- Conserver des contrats ciblés : un service de calcul de coûts ne devrait pas dépendre d'un client HTTP ou d'un repository s'il peut recevoir les données nécessaires en paramètres.
- Assembler les dépendances au démarrage ou aux frontières prévues, sans reconstruire inutilement une couche ou un pool à chaque requête.
- Éviter les cycles de ZLayer, les dépendances croisées entre services et les dépendances inverses vers la couche HTTP ou de persistance.
- Respecter une direction de dépendance cohérente. L'architecture exacte reste celle validée dans le repository ; ne pas inventer de packages pour l'appliquer.
8. HTTP et sérialisation
- Garder les handlers et routes minces : décoder et valider les entrées, appeler les services, encoder le résultat ou traduire l'erreur.
- Définir des contrats d'entrée et sortie typés, valider les champs et conserver une sérialisation cohérente.
- Utiliser des statuts HTTP appropriés, notamment pour validation, ressource absente, conflit et erreurs serveur/fournisseur.
- Documenter les contrats d'API et actualiser les schémas OpenAPI si le repository en utilise.
- Ne pas exposer directement les exceptions SQL, traces ou objets internes contenant des secrets.
- Utiliser des clients HTTP réutilisables et des limites/timeout adaptés pour les appels externes.
- Ne jamais retourner des données fictives en cas d'erreur de base de données ou de fournisseur IA.
9. PostgreSQL et persistance
- Utiliser la bibliothèque de persistance effectivement retenue dans le projet ; ne pas introduire Doobie et ZIO Quill simultanément par défaut.
- Isoler les requêtes et détails de stockage dans la couche d'accès aux données prévue.
- Utiliser des requêtes paramétrées et des types de mapping explicites ; ne pas construire de SQL à partir d'une concaténation de saisies utilisateur.
- Utiliser des migrations versionnées et reproductibles ; ne pas modifier rétroactivement une migration déjà appliquée dans un environnement partagé.
- Utiliser des contraintes de base (unicité, clés étrangères, vérifications) pour les invariants qui doivent résister à la concurrence.
- Utiliser les transactions pour les opérations atomiques et une stratégie explicite pour les doublons, conflits et retries.
- Préférer des agrégations, filtres et paginations SQL adaptés aux grands volumes, sans requêtes N+1 inutiles. Vérifier les index selon les usages réels.
- Réutiliser un pool de connexions correctement configuré et géré par le cycle de vie de l'application.
- Tester les repositories sur PostgreSQL réel en environnement de test, pas seulement contre une simulation ou une base mémoire au comportement différent.
10. Types et calculs spécifiques à IA Token Scope
- Représenter les compteurs de tokens par des entiers suffisamment larges (Long ou autre type justifié), avec validation et protection contre les débordements si le risque existe.
- Utiliser BigDecimal construit à partir de valeurs décimales fiables (par exemple des chaînes décimales), pas de Double/`Float` pour les prix, tarifs et coûts.
- Définir une règle d'arrondi explicite et cohérente, ainsi qu'une précision de stockage PostgreSQL suffisante (NUMERIC adapté).
- Calculer les coûts avec les unités tarifaires exactes et distinguer les catégories d'usage facturées selon le fournisseur.
- Ne pas transformer un tarif inconnu en coût zéro ; modéliser et propager la disponibilité de l'information.
- Utiliser Instant pour les instants stockés lorsque pertinent et des zones explicites pour les périodes calendaires.
- Injecter l'horloge ou passer le temps en paramètre dans les calculs qui en dépendent ; avec ZIO, privilégier le service Clock approprié.
- Valider la cohérence des agrégats, les entrées négatives, les réponses incomplètes, les devises et les éventuels doublons.
- Tester séparément la normalisation des usages fournisseurs, la tarification et la persistance des événements.
11. Tests Scala
- Utiliser le framework de test configuré dans le repository (ZIO Test si retenu, sinon l'outil existant). Ne pas multiplier les frameworks inutilement.
- Tester les fonctions pures directement, sans infrastructure artificielle.
- Avec ZIO Test, utiliser des couches de test explicites, une horloge contrôlée lorsque nécessaire et les primitives de test adaptées aux effets.
- Utiliser des tests paramétrés ou basés sur des propriétés pour les invariants utiles : coût non négatif sous tarifs valides, normalisation, précision et agrégations.
- Tester les erreurs métier typées, pas seulement l'exécution heureuse ; vérifier le comportement observable des services.
- Couvrir les cas limites de calculs, les compteurs importants, les arrondis, l'absence de tarifs et les périodes temporelles.
- Tester les transactions, contraintes, migrations et concurrence contre PostgreSQL de test réel.
- Tester les routes HTTP avec la pile réellement utilisée lorsque cela apporte de la confiance ; vérifier les statuts, corps, erreurs et effets persistés.
- Isoler les appels externes non déterministes dans les tests unitaires ; ne pas confondre fixtures et validation réelle des intégrations. Ne jamais utiliser un fournisseur payant ou de vraies clés sans autorisation.
- Ne pas utiliser de temporisations arbitraires pour résoudre des tests de concurrence instables. Rendre les attentes explicites et bornées.
- Exécuter les suites complètes et contrôles définis par le repository avant toute fusion ; ne jamais déclarer une suite réussie sans l'avoir exécutée.
12. Performance, ressources et qualité
- Mesurer avant d'optimiser ; éviter les micro-optimisations qui compromettent la lisibilité sans bénéfice démontré.
- Préférer des opérations bornées, une pagination adaptée, des flux si justifiés et des stratégies de concurrence explicites.
- Si une récursion est utilisée pour un grand volume, vérifier sa sûreté de pile (@tailrec lorsque applicable ou une composition adaptée).
- Réutiliser les ressources lourdes et maîtriser leur cycle de vie ; éviter la création de pools ou clients par appel.
- Prendre en compte les coûts des appels fournisseurs, les retries, les limites de débit et les erreurs partielles.
- Ne pas introduire de cache ou de parallélisme global sans besoin mesuré et sans stratégie de cohérence.
- Supprimer les imports inutilisés, branches inaccessibles, abstractions sans usage et traces temporaires, après vérification des usages réels.
- Respecter la limite de 400 lignes et les contrôles de formatage, compilation, analyse statique et tests définis dans AGENTS.md.
13. Checklist avant validation du backend
- [ ] Les fonctions métier sont pures lorsque possible, les effets sont explicites et les types rendent les invariants compréhensibles.
- [ ] Les erreurs attendues sont représentées et traitées correctement ; aucune erreur n'est masquée.
- [ ] Les dépendances sont injectées, les responsabilités sont cohérentes et aucun cycle n'est introduit.
- [ ] Les ressources, opérations bloquantes et accès concurrents sont gérés correctement.
- [ ] Les montants, tokens, dates et tarifs utilisent les types et règles adéquats.
- [ ] Les contrats HTTP et migrations sont compatibles ou leurs changements sont documentés et validés.
- [ ] Les tests adaptés ont été ajoutés et exécutés, y compris les tests PostgreSQL réels lorsque concernés.
- [ ] Le code ne contient pas de données mockées présentées comme réelles, de secrets, de code mort ou de dépassement de la limite de 400 lignes.
- [ ] Les vérifications globales d'AGENTS.md et le workflow Git ont été respectés.