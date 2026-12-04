# TokenScope

**Suivez votre consommation de tokens IA et son coût, en local.**

TokenScope centralise les consommations de modèles d'IA (OpenAI, Anthropic, modèles locaux, etc.), calcule leur coût estimé et les présente dans un tableau de bord. Il peut aussi importer automatiquement l'usage de Claude Code et de Codex à partir de leurs journaux locaux.

Projet universitaire de programmation fonctionnelle en Scala.

> **État du projet :** en cours de développement. Le backend démarre et expose `/health` et Swagger ; les fonctionnalités métier et le frontend sont en cours de réalisation. Ce README sera complété selon le [PRD §19](docs/PRD.md#19-readme-attendu).

## Organisation du repository

| Dossier ou fichier | Rôle |
|---|---|
| [`backend/`](backend/) | API REST Scala 3 + ZIO : **toute la logique métier** |
| [`frontend/`](frontend/) | Interface React : **affichage uniquement** |
| [`docs/architecture.md`](docs/architecture.md) | Architecture : couches, dépendances, où placer quoi. **À lire en premier** |
| [`docs/PRD.md`](docs/PRD.md) | Spécification fonctionnelle et technique complète |
| [`AGENTS.md`](AGENTS.md), [`CLAUDE.md`](CLAUDE.md), [`Scala.md`](Scala.md) | Règles de développement, pour les humains comme pour les agents IA |

```text
frontend (affichage) ──HTTP──▶ backend/api ──▶ application ──▶ domain (règles pures)
                                                     ▲
                                  infrastructure ────┘ (PostgreSQL, mémoire, fichiers)
```

## Démarrage rapide

Prérequis : JDK 21+ et sbt.

```bash
cd backend
STORAGE=memory sbt run     # API sur http://localhost:8080, sans base de données
sbt test                   # tests unitaires
```

- Santé : <http://localhost:8080/health>
- Documentation interactive de l'API : <http://localhost:8080/docs>

Le lancement complet avec PostgreSQL et le frontend (`docker compose up --build`) sera disponible prochainement.
