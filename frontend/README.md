# Frontend TokenScope

Interface web React + TypeScript + Vite. Elle **affiche** les consommations, les coûts et les statistiques renvoyés par l'API du backend, et ne calcule elle-même aucun coût ni aucune statistique (PRD §7.9).

## Écrans

| Route | Écran | Contenu |
|---|---|---|
| — | Connexion | Affichée à tout utilisateur sans session valide : connexion ou création de compte (identifiant et mot de passe). Un 401 sur n'importe quel appel ramène à cet écran |
| `/` | Dashboard | Filtres (période, projet, fournisseur, modèle, statut, source), indicateurs, catégories de tokens, couverture des données, séries quotidiennes, répartitions, Top N, activité récente, export CSV, synchronisation des sessions locales |
| `/requests` | Requests | Historique filtrable, trié et paginé ; ajout, détail, modification et suppression avec confirmation ; export CSV |
| `/projects` | Projects | Projets et leurs totaux, création, accès au dashboard filtré |
| `/settings` | Settings | Compte connecté et jeton de télémétrie, fournisseurs, modèles et tarifs (en dollars par million de tokens), état de l'import local |

Les filtres, la page et le tri sont conservés dans l'URL : ils survivent à un rechargement, à une modification et peuvent être partagés en lien. Les données de démonstration portent toujours un badge **Demo**.

## Commandes

| Objectif | Commande |
|---|---|
| Installer | `npm ci` |
| Développer (port 5173, `/api` relayé vers `localhost:8080`) | `npm run dev` |
| Changer l'adresse du backend en développement | `BACKEND_URL=http://localhost:18080 npm run dev` |
| Vérifier | `npm run lint && npx tsc -b && npm run build` |

En production (Docker Compose), l'image construit l'application puis la sert avec nginx sur le port 3000 ; nginx relaie `/api` vers le service `backend` ([nginx.conf](nginx.conf)). Les versions des dépendances sont fixées exactement dans `package.json`.

## Organisation

```text
frontend/src/
├── main.tsx        Démarrage
├── app/            Routeur, layout (navigation latérale, thème), provider TanStack Query
├── data/           ACCÈS AUX DONNÉES : seul endroit qui appelle le backend
├── features/       FONCTIONNALITÉS : dashboard/, requests/, projects/, settings/, imports/, filters/
├── components/     AFFICHAGE RÉUTILISABLE : reçoit tout par props, n'appelle jamais l'API
└── lib/            Formatage d'affichage (montants, tokens, dates), périodes, couleurs
```

`data/` ne contient pas le backend : il contient les fonctions qui **envoient des requêtes** au backend, puis retournent les réponses aux pages. Les règles détaillées et le sens des dépendances se trouvent dans [docs/architecture.md §4](../docs/architecture.md#4-frontend).

## Conventions d'affichage

- Une valeur inconnue (tokens, coût, latence, tarif) s'affiche `—`, jamais `0`.
- Les montants arrivent en chaînes décimales ; ils ne sont convertis en nombre que pour l'échelle des graphiques.
- Les dates sont affichées dans le fuseau du navigateur ; les séries quotidiennes et les périodes du dashboard sont en jours UTC, comme dans le backend.
- Chaque fournisseur a une couleur fixe dans tous les graphiques ([lib/colors.ts](src/lib/colors.ts)).

## Télémétrie

Settings permet d'activer la télémétrie du compte et affiche les réglages Claude Code et Codex à copier, avec le jeton personnel et un projet au choix. Le Dashboard s'abonne aux notifications SSE de l'utilisateur et recharge ses données à chaque nouvelle consommation, ou toutes les 30 s si le flux est indisponible. L'adresse du Collector affichée vient de `VITE_OTLP_ENDPOINT`, fixée au build (argument Docker, alimenté par `OTLP_PUBLIC_ENDPOINT` dans Compose) ; sans elle, `http://127.0.0.1:4318`. `npm test` exécute les tests `node:test` du panneau et du flux. Détails : [docs/telemetry.md](../docs/telemetry.md).
