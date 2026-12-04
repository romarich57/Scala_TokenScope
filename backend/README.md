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
│   │   ├── Main.scala        Point d'entrée : assemble les couches et démarre le serveur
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
- Docker, uniquement pour `sbt it/test` et pour le mode PostgreSQL

## Commandes

| Objectif | Commande |
|---|---|
| Lancer l'API en mémoire, sans base | `STORAGE=memory sbt run` |
| Choisir le port | `SERVER_PORT=18080 STORAGE=memory sbt run` |
| Tests unitaires et de concurrence | `sbt test` |
| Tests d'intégration PostgreSQL | `sbt it/test` |
| Vérifier le formatage | `sbt scalafmtCheckAll scalafmtSbtCheck` |
| Formater | `sbt scalafmtAll scalafmtSbt` |

Une fois l'API démarrée :

- `http://localhost:8080/health` renvoie `{"status":"UP"}` ;
- `http://localhost:8080/docs` affiche Swagger UI.

## Variables d'environnement

| Variable | Valeurs | Défaut |
|---|---|---|
| `SERVER_PORT` | 1 à 65535 | `8080` |
| `STORAGE` | `memory` ou `postgres` | `postgres` |

Une valeur invalide empêche le démarrage, avec un message qui liste toutes les erreurs.
