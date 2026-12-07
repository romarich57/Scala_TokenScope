# The build stages run on the builder's own platform (no emulation); their output does not depend
# on the CPU, so an amd64 image can be built quickly from an arm64 machine.
FROM --platform=$BUILDPLATFORM node:22-alpine AS build

WORKDIR /workspace
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
# Public Collector address shown in Settings; empty = local Collector (see TelemetryPanel.tsx).
ARG VITE_OTLP_ENDPOINT=
ENV VITE_OTLP_ENDPOINT=$VITE_OTLP_ENDPOINT
RUN npm run build

# Static server on port 3000 that also proxies /api to the backend (PRD §15.1), so the browser
# talks to a single origin and no CORS setup is needed.
FROM nginx:1.29-alpine

COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /workspace/dist /usr/share/nginx/html
EXPOSE 3000
HEALTHCHECK --interval=10s --timeout=3s --retries=6 \
  CMD wget -q -O /dev/null http://127.0.0.1:3000/ || exit 1
