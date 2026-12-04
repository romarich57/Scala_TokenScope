# `api` — exposition HTTP

Traduit les requêtes HTTP en appels de services `application`, puis les résultats en réponses HTTP. Ne contient aucune règle métier.

## Organisation

| Élément | Contenu | État |
|---|---|---|
| `HealthEndpoints.scala` | `GET /health` | ✅ existe |
| `ApiDocs.scala` | Swagger UI sur `/docs`, généré à partir des endpoints déclarés | ✅ existe |
| `<Ressource>Endpoints.scala` | Un fichier par ressource : `RequestEndpoints`, `StatsEndpoints`, `ProjectEndpoints`, `ModelEndpoints`, `ImportEndpoints` (P1) | à venir |
| `dto/` | Formes JSON des requêtes et réponses, et leur conversion vers et depuis le `domain`. Les montants sont sérialisés en chaînes (PRD §11.1) | à venir |
| `ApiErrors.scala` | Conversion des erreurs métier en statuts HTTP et au format JSON standard (PRD §12) | à venir |
| `csv/` | Génération de l'export CSV : échappement, protection contre les formules (PRD FR-08) | à venir |

## Règles

- Les endpoints sont déclarés avec l'API `Endpoint` de ZIO HTTP, puis **ajoutés dans `ApiDocs`** pour apparaître dans Swagger.
- Un handler décode, appelle **un** service et encode. S'il contient un `if` métier, ce code appartient à `application` ou à `domain`.
- Les types du `domain` ne sont pas exposés directement en JSON : on passe par un DTO, pour que le contrat de l'API reste stable quand le modèle interne évolue.
- Ne dépend jamais de `infrastructure`.
