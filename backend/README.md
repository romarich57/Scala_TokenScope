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
│   │   ├── Main.scala        Point d'entrée : charge la configuration et démarre le serveur
│   │   ├── AppLayers.scala   Assemblage du stockage et des services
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
- Aucun Docker requis en mode mémoire. Le mode PostgreSQL et ses tests d'intégration sont à venir.

## Commandes

| Objectif | Commande |
|---|---|
| Lancer l'API en mémoire, sans base | `STORAGE=memory sbt run` |
| Choisir le port | `SERVER_PORT=18080 STORAGE=memory sbt run` |
| Tests unitaires, de concurrence et d'API en mémoire | `sbt test` |
| Vérification complète du backend mémoire | `sbt -batch clean compile test scalafmtCheckAll scalafmtSbtCheck` |
| Vérifier le formatage | `sbt scalafmtCheckAll scalafmtSbtCheck` |
| Formater | `sbt scalafmtAll scalafmtSbt` |

Une fois l'API démarrée :

- `http://localhost:8080/health` renvoie `{"status":"UP"}` ;
- `http://localhost:8080/health/ready` renvoie `{"status":"UP","storage":"memory"}` ;
- `http://localhost:8080/docs` affiche Swagger UI ; le contrat est aussi accessible sur `/openapi.json`.

L'API `/api/v1` expose les projets, fournisseurs, modèles, consommations et statistiques.
Les consommations peuvent être exportées via `GET /api/v1/requests/export/csv`.
La démonstration est chargée uniquement sur demande :

```bash
curl -fsS -X POST http://localhost:8080/api/v1/demo/load
```

Le catalogue initial est chargé au démarrage. Les données mémoire, dont celles de démonstration, sont perdues à l'arrêt du serveur.

## Variables d'environnement

| Variable | Valeurs | Défaut |
|---|---|---|
| `SERVER_PORT` | 1 à 65535 | `8080` |
| `STORAGE` | `memory` (disponible) ou `postgres` (à venir) | `postgres` |
| `CORS_ALLOWED_ORIGINS` | Origines HTTP(S) séparées par une virgule | `http://localhost:3000,http://localhost:5173` |

Une valeur invalide empêche le démarrage, avec un message qui liste toutes les erreurs.
