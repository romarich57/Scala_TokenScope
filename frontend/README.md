# Frontend TokenScope

Interface web React + TypeScript + Vite. Elle **affiche** les consommations, les coûts et les statistiques renvoyés par l'API du backend, et ne calcule elle-même aucun coût ni aucune statistique (PRD §7.9).

> **État :** l'application n'est pas encore initialisée. Ce document fixe l'organisation à respecter lors de sa création.

## Initialisation (à faire une seule fois)

Depuis la racine du repository :

```bash
npm create vite@latest frontend -- --template react-ts
```

Vite signale que le dossier n'est pas vide, parce qu'il contient ce README : choisir de conserver les fichiers existants. Ajouter ensuite les dépendances prévues (PRD §7.1) : React Router, TanStack Query, Recharts, Tailwind CSS et Lucide React.

Configurer le proxy de développement dans `vite.config.ts` pour que `/api` soit redirigé vers le backend (`http://localhost:8080` par défaut).

## Organisation

```text
frontend/src/
├── main.tsx        Démarrage
├── app/            Routeur, layout, providers (TanStack Query)
├── data/           ACCÈS AUX DONNÉES : seul endroit qui appelle le backend (requêtes HTTP)
├── features/       FONCTIONNALITÉS : dashboard/, requests/, imports/ (P1)
├── components/     AFFICHAGE RÉUTILISABLE : reçoit tout par props, n'appelle jamais l'API
└── lib/            Formatage d'affichage (montants, tokens, dates)
```

Tout ce dossier est du code frontend (TypeScript) exécuté dans le navigateur. `data/` ne contient pas le backend : il contient les fonctions qui **envoient des requêtes** au backend, puis retournent les réponses aux pages.

Les règles détaillées, le sens des dépendances et un exemple de flux de données se trouvent dans [docs/architecture.md §4](../docs/architecture.md#4-frontend).

## Commandes prévues

| Objectif | Commande |
|---|---|
| Installer | `npm ci` |
| Développer | `npm run dev` |
| Vérifier | `npm run lint && npx tsc --noEmit` |
| Construire | `npm run build` |
