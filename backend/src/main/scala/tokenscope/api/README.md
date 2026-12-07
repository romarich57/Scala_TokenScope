# `api` — exposition HTTP

Traduit les requêtes HTTP en appels de services `application`, puis les résultats en réponses HTTP. Ne contient aucune règle métier.

## Organisation

| Élément | Contenu | État |
|---|---|---|
| `HealthEndpoints.scala` | `GET /health` et `GET /health/ready` | ✅ existe |
| `ApiDocs.scala` | Swagger UI sur `/docs` et contrat généré sur `/openapi.json` | ✅ existe |
| `<Ressource>Endpoints.scala` | Comptes et session, consommations, statistiques, projets, fournisseurs, modèles, démo, export et import local | ✅ existe |
| `AuthMiddleware.scala` | Lit le cookie `tokenscope_session` et fournit l'utilisateur courant (`UserId`) aux routes protégées, sinon 401 | ✅ existe |
| `dto/` | Contrats JSON et conversions. Les montants sont des chaînes et les valeurs inconnues sont `null` (PRD §11.1) | ✅ existe |
| `ApiErrors.scala` | Statuts et corps JSON des erreurs métier et de décodage (PRD §12) | ✅ existe |
| `csv/` | Export CSV UTF-8 : échappement et protection contre les formules (PRD FR-08) | ✅ existe |
| `ApiRoutes.scala` | Assemblage des routes, limite de 1 Mio par requête et origines CORS autorisées | ✅ existe |

## Règles

- Les endpoints sont déclarés avec l'API `Endpoint` de ZIO HTTP, puis **ajoutés dans `ApiDocs`** pour apparaître dans Swagger.
- Un handler décode, appelle **un** service et encode. S'il contient un `if` métier, ce code appartient à `application` ou à `domain`.
- Les types du `domain` ne sont pas exposés directement en JSON : on passe par un DTO, pour que le contrat de l'API reste stable quand le modèle interne évolue.
- Ne dépend jamais de `infrastructure`.
