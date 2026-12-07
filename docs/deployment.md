# Déploiement sur un serveur

Ce document décrit l'installation de TokenScope sur un serveur Linux exposé sur Internet, derrière un nginx hôte qui termine TLS. L'instance de démonstration est <https://tokenscope.romdev.cloud>.

## Architecture

```text
Navigateur ──HTTPS──▶ nginx hôte ──/──────▶ frontend (127.0.0.1:3270) ──/api──▶ backend ──▶ PostgreSQL
CLI locale ──HTTPS──▶ nginx hôte ──/otlp/─▶ Collector (127.0.0.1:4318) ──────────▶ backend
```

- Les conteneurs ne publient leurs ports que sur `127.0.0.1` ; seul nginx est joignable de l'extérieur.
- Claude Code et Codex tournent sur le poste de chaque utilisateur et exportent vers `https://<domaine>/otlp`. Le jeton personnel affiché dans Settings rattache les consommations au bon compte.
- `docker-compose.prod.yml` ajoute les redémarrages automatiques et remplace les dossiers d'import par des dossiers vides en mémoire. Sur un serveur partagé, l'import local lirait sinon les journaux du serveur lui-même, et n'importe quel compte pourrait les importer. Les consommations arrivent par la télémétrie.

## Images

Les étapes de compilation des Dockerfiles s'exécutent sur la plateforme de la machine qui construit : une image amd64 se construit rapidement depuis un Mac arm64. L'adresse publique du Collector est fixée au build du frontend.

```bash
docker buildx build --platform linux/amd64 -t tokenscope-backend:latest --load backend
docker buildx build --platform linux/amd64 -t tokenscope-frontend:latest --load \
  --build-arg VITE_OTLP_ENDPOINT=https://tokenscope.romdev.cloud/otlp frontend
docker buildx build --platform linux/amd64 -t tokenscope-collector:latest --load \
  -f backend/Collector.Dockerfile backend
docker save tokenscope-backend tokenscope-frontend tokenscope-collector | gzip \
  | ssh ubuntu@<serveur> 'gunzip | docker load'
```

Les noms `tokenscope-<service>` correspondent au projet Compose `tokenscope` : Compose réutilise ces images sans reconstruire. Construire directement sur le serveur (`up --build`) fonctionne aussi, mais demande environ 3 Go de disque supplémentaires pour sbt et ses dépendances.

## Première installation

1. Cloner le dépôt dans `~/apps/tokenscope` et créer `.env` (droits `600`, jamais versionné) :

   ```bash
   COMPOSE_PROJECT_NAME=tokenscope
   POSTGRES_PASSWORD=<openssl rand -hex 24>
   BACKEND_PORT=3271
   FRONTEND_PORT=3270
   OTLP_PUBLIC_ENDPOINT=https://tokenscope.romdev.cloud/otlp
   CORS_ALLOWED_ORIGINS=https://tokenscope.romdev.cloud
   ```

2. Obtenir le certificat : `sudo certbot certonly --nginx -d tokenscope.romdev.cloud`.
3. Installer le site nginx ci-dessous dans `/etc/nginx/sites-available/`, le lier dans `sites-enabled/`, puis `sudo nginx -t && sudo systemctl reload nginx`.
4. Charger les images (section précédente), puis démarrer :

   ```bash
   docker compose -f docker-compose.yml -f docker-compose.prod.yml --profile telemetry up -d --wait
   ```

Les migrations Flyway s'appliquent au démarrage du backend. La base reste dans le volume `tokenscope_tokenscope-data`.

## Site nginx

```nginx
server {
    listen 80;
    listen [::]:80;
    server_name tokenscope.romdev.cloud;
    location / { return 301 https://$host$request_uri; }
}

server {
    listen 443 ssl;
    listen [::]:443 ssl;
    http2 on;
    server_name tokenscope.romdev.cloud;

    ssl_certificate /etc/letsencrypt/live/tokenscope.romdev.cloud/fullchain.pem;
    ssl_certificate_key /etc/letsencrypt/live/tokenscope.romdev.cloud/privkey.pem;
    include /etc/letsencrypt/options-ssl-nginx.conf;
    ssl_dhparam /etc/letsencrypt/ssl-dhparams.pem;

    add_header Strict-Transport-Security "max-age=31536000" always;
    add_header X-Frame-Options SAMEORIGIN always;
    add_header X-Content-Type-Options nosniff always;
    add_header Referrer-Policy strict-origin-when-cross-origin always;

    # /otlp/v1/logs est relayé vers /v1/logs du Collector.
    location /otlp/ {
        proxy_pass http://127.0.0.1:4318/;
        proxy_http_version 1.1;
        proxy_set_header Host $host;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        client_max_body_size 4m;
    }

    location / {
        proxy_pass http://127.0.0.1:3270;
        proxy_http_version 1.1;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        # Le flux SSE doit atteindre le navigateur sans mise en tampon.
        proxy_buffering off;
        proxy_read_timeout 120s;
    }
}
```

## Mise à jour

Reconstruire et charger les images, puis, sur le serveur :

```bash
cd ~/apps/tokenscope && git pull --ff-only
docker compose -f docker-compose.yml -f docker-compose.prod.yml --profile telemetry up -d --wait
```

## Limites de cette instance

- L'inscription est ouverte et les mots de passe sont stockés en clair, par choix de simplicité (voir AGENTS.md §2). Ne pas réutiliser un mot de passe important.
- Les sessions sont en mémoire : un redémarrage du backend déconnecte tout le monde, sans perte de données.
- L'import local et le bouton de démonstration restent disponibles, mais l'import ne trouve rien sur le serveur.
