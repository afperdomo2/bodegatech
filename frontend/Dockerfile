# syntax=docker/dockerfile:1

# =============================================================================
# BodegaTech — SPA Angular + Nginx
#
# Multi-stage: compila con Node y sirve estáticos desde Nginx sin privilegios
# (uid 101, puerto 8080). El entorno no se hornea: API_URL y
# REGISTRATION_ENABLED se aplican al arrancar en /config.json (ADR-0016).
#
#   docker build -t bodegatech-frontend frontend
# =============================================================================

# --- Build -------------------------------------------------------------------
FROM node:22-alpine AS build
WORKDIR /app

# Versión exacta del gestor: el lockfile es inmutable en el build.
RUN npm install --global pnpm@10.30.3

# .npmrc fija el comportamiento de pnpm (hoisting y peers).
COPY package.json pnpm-lock.yaml pnpm-workspace.yaml .npmrc ./
RUN --mount=type=cache,id=pnpm-store,target=/root/.local/share/pnpm/store \
    pnpm install --frozen-lockfile

# Solo lo que necesita ng build: el resto (e2e, coverage, tests) no entra.
COPY angular.json tsconfig.json tsconfig.app.json tailwind.config.ts .postcssrc.json ./
COPY public ./public
COPY src ./src

ENV CI=true
RUN pnpm exec ng build --configuration production

# --- Runtime -----------------------------------------------------------------
FROM nginxinc/nginx-unprivileged:alpine AS runtime

COPY nginx/default.conf /etc/nginx/conf.d/default.conf
COPY --chmod=0755 nginx/40-runtime-config.sh /docker-entrypoint.d/40-runtime-config.sh
# uid 101 debe poder reescribir config.json al arrancar.
COPY --from=build --chown=101:101 /app/dist/bodegatech-ui/browser /usr/share/nginx/html

USER 101
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=3s --start-period=10s --retries=3 \
    CMD wget -qO- http://127.0.0.1:8080/healthz >/dev/null || exit 1
