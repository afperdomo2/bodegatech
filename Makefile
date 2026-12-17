# BodegaTech — comandos de desarrollo
#
# Uso:
#   make              lista los comandos disponibles
#   make <comando>    ejecuta un comando
#   make <comando> VAR=valor
#
# Los targets públicos son estables: docs, CI y RUNBOOK dependen de sus nombres.

# --- Configuración ---------------------------------------------------------

SHELL := /bin/bash
.SHELLFLAGS := -eu -o pipefail -c
.DEFAULT_GOAL := help
.DELETE_ON_ERROR:
MAKEFLAGS += --no-builtin-rules
.SUFFIXES:

COMPOSE ?= docker compose -f compose.dev.yml
E2E_COMPOSE ?= docker compose -f compose.e2e.yml
OBS_COMPOSE ?= docker compose -f observability/compose.yml

GRADLE ?= ./gradlew
PNPM ?= pnpm
TF ?= terraform
CURL ?= curl

FRONTEND ?= frontend
API_PORT ?= 8080
MANAGEMENT_PORT ?= 8081

IMAGE_TAG ?= local
IMAGE_VERSION ?= $(shell git describe --tags --abbrev=0 2>/dev/null | sed 's/^v//')
APP_VERSION ?= $(or $(IMAGE_VERSION),0.0.0-SNAPSHOT)
BACKEND_IMAGE ?= bodegatech-backend:$(IMAGE_TAG)
FRONTEND_IMAGE ?= bodegatech-frontend:$(IMAGE_TAG)

TF_BOOTSTRAP := terraform/bootstrap/state
TF_DEV := terraform/environments/dev
TF_STAGING := terraform/environments/staging
TF_PROD := terraform/environments/prod

CLOUDFLARED ?= $(HOME)/bin/cloudflared
# "latest" descarga la última release; fija una versión (p. ej. 2026.1.0) para builds reproducibles.
CLOUDFLARED_VERSION ?= latest
HOST_ARCH ?= $(shell uname -m)
CF_ARCH ?= $(if $(filter aarch64 arm64,$(HOST_ARCH)),arm64,amd64)
CLOUDFLARED_URL ?= https://github.com/cloudflare/cloudflared/releases/$(if $(filter latest,$(CLOUDFLARED_VERSION)),latest/download,download/$(CLOUDFLARED_VERSION))/cloudflared-linux-$(CF_ARCH)

.PHONY: help \
	setup env env-check env-check-template hooks \
	up down reset seed logs db-logs psql \
	backend build-backend health \
	install install-frontend frontend build-frontend config-frontend lint format format-check lint-fix \
	test check-docker test-backend test-backend-coverage test-frontend test-frontend-coverage test-class \
	e2e-up e2e-down e2e-reset test-e2e \
	image-backend image-frontend images \
	tf-fmt tf-fmt-check tf-validate tf-bootstrap tf-init tf-init-reconfigure tf-plan tf-apply tf-output tf-destroy \
	tf-init-staging tf-init-reconfigure-staging tf-validate-staging tf-plan-staging tf-apply-staging tf-output-staging tf-destroy-staging \
	tf-init-prod tf-init-reconfigure-prod tf-validate-prod tf-plan-prod tf-apply-prod tf-output-prod tf-destroy-prod \
	aws-doctor \
	tunnel-install tunnel \
	backend-obs obs-up obs-down obs-reset obs-logs logs-backend obs-test-rules demo-errors \
	adr docs-check \
	build clean

##@ Ayuda

help: ## Lista los comandos disponibles
	@awk 'BEGIN { FS = ":.*## "; printf "\nUso: make \033[36m<comando>\033[0m\n" } \
		/^##@/ { printf "\n\033[1m%s\033[0m\n", substr($$0, 5); next } \
		/^[a-zA-Z0-9_-]+:.*## / { printf "  \033[36m%-28s\033[0m %s\n", $$1, $$2 }' \
		$(MAKEFILE_LIST)

##@ Primeros pasos

setup: env install up hooks ## Primera vez: .env, dependencias, PostgreSQL y hooks
	@echo "Listo. Completa API_KEY en .env y ejecuta: make env-check && make backend"

env: ## Crea .env desde .env.example si no existe
	@if [ ! -f .env ]; then \
		test -f .env.example || { echo "Falta .env.example" >&2; exit 1; }; \
		cp .env.example .env; \
		echo "Creado .env desde .env.example"; \
	fi

env-check: ## Valida .env y las variables obligatorias del perfil (PROFILE=dev)
	./scripts/check-env.sh

env-check-template: ## Valida .env.example y docs/operations/configuration.md contra application*.yml
	./scripts/check-env.sh --template

hooks: ## Instala los git hooks del repo (core.hooksPath)
	git config core.hooksPath .githooks
	@echo "Hooks instalados desde .githooks/"

##@ Base de datos (desarrollo)

up: env ## Levanta PostgreSQL
	$(COMPOSE) up -d

down: env ## Detiene PostgreSQL (conserva los datos)
	$(COMPOSE) down

reset: env ## Borra el volumen de PostgreSQL y lo recrea
	$(COMPOSE) down -v
	$(COMPOSE) up -d --wait

seed: env ## Recrea la BD y arranca el backend con datos de ejemplo (borra el volumen)
	$(COMPOSE) down -v
	$(COMPOSE) up -d --wait
	@echo "Arrancando backend: Liquibase aplicará esquema + datos semilla. Ctrl-C para salir."
	$(GRADLE) bootRun

db-logs: env ## Sigue los logs de PostgreSQL
	$(COMPOSE) logs -f postgres

logs: db-logs # Alias histórico de db-logs (no se lista en help)

psql: env ## Abre psql en la base de datos de desarrollo
	$(COMPOSE) exec postgres sh -c 'psql -U "$$POSTGRES_USER" -d "$$POSTGRES_DB"'

##@ Backend

backend: ## Arranca el backend en :8080
	$(GRADLE) bootRun

build-backend: ## Compila el backend sin tests
	$(GRADLE) clean build -x test

health: ## Consulta el health check del backend (puerto de management)
	@curl -fsS --max-time 5 http://localhost:$(MANAGEMENT_PORT)/actuator/health && echo

##@ Frontend

install-frontend: ## Instala las dependencias del frontend
	cd $(FRONTEND) && $(PNPM) install

install: install-frontend # Alias histórico de install-frontend (no se lista en help)

frontend: ## Arranca el frontend en :4200
	cd $(FRONTEND) && $(PNPM) start

build-frontend: ## Lint + build del frontend
	cd $(FRONTEND) && $(PNPM) build

config-frontend: ## Escribe config.json runtime desde API_URL/REGISTRATION_ENABLED
	./scripts/frontend-config.sh

lint: ## ESLint del frontend (sin corregir)
	cd $(FRONTEND) && $(PNPM) lint

format: ## Prettier del frontend (reescribe)
	cd $(FRONTEND) && $(PNPM) format

format-check: ## Prettier del frontend (comprueba, sin escribir)
	cd $(FRONTEND) && $(PNPM) format:check

lint-fix: ## ESLint del frontend con --fix
	cd $(FRONTEND) && $(PNPM) lint:fix

##@ Tests

check-docker:
	@docker info >/dev/null 2>&1 || { \
		echo "Docker no está corriendo; los tests de repositorio y E2E lo necesitan." >&2; \
		exit 1; \
	}

test: test-backend test-frontend ## Tests de backend y frontend

test-backend: check-docker ## Corre todos los tests del backend (requiere Docker)
	$(GRADLE) test

test-backend-coverage: check-docker ## Tests backend + reporte y umbral de cobertura (85/75)
	$(GRADLE) test jacocoTestReport jacocoTestCoverageVerification
	@echo "Cobertura: build/reports/jacoco/test/html/index.html"

test-frontend: ## Corre los tests del frontend (Vitest, sin watch)
	cd $(FRONTEND) && CI=true $(PNPM) test --watch=false

test-frontend-coverage: ## Tests frontend + reporte y umbral de cobertura
	cd $(FRONTEND) && CI=true $(PNPM) test:coverage --watch=false
	@echo "Cobertura: frontend/coverage/index.html"

test-class: ## Un solo test: make test-class TESTS="...Product*"
	@test -n "$(TESTS)" || { echo 'Falta TESTS="com.afperdomo.bodegatech.module.product.*"' >&2; exit 1; }
	$(GRADLE) test --tests "$(TESTS)"

##@ E2E (Playwright + PostgreSQL aislado)

e2e-up: check-docker ## Levanta PostgreSQL de E2E en :5433
	$(E2E_COMPOSE) up -d --wait

e2e-down: ## Borra el contenedor y el volumen de E2E
	$(E2E_COMPOSE) down -v

e2e-reset: e2e-down e2e-up ## Reinicia la base E2E desde el seed

test-e2e: ## Backend E2E + Playwright (exige :8080 libre)
	./scripts/e2e.sh

##@ Imágenes Docker (staging/prod)

image-backend: ## Construye la imagen del backend (APP_VERSION desde el último tag)
	docker build --build-arg APP_VERSION=$(APP_VERSION) -t $(BACKEND_IMAGE) .

image-frontend: ## Construye la imagen de la SPA con Nginx
	docker build -t $(FRONTEND_IMAGE) $(FRONTEND)

images: image-backend image-frontend ## Construye ambas imágenes
	@echo "Imágenes: $(BACKEND_IMAGE) y $(FRONTEND_IMAGE)"

##@ Terraform

tf-fmt: ## Formatea todos los .tf y .tfvars
	$(TF) fmt -recursive terraform

tf-fmt-check: ## Comprueba el formato de Terraform sin escribir (CI)
	$(TF) fmt -recursive -check -diff terraform

tf-bootstrap: ## Crea el bucket S3 del state (una sola vez)
	@test -f $(TF_BOOTSTRAP)/terraform.tfvars || cp $(TF_BOOTSTRAP)/terraform.tfvars.example $(TF_BOOTSTRAP)/terraform.tfvars
	cd $(TF_BOOTSTRAP) && $(TF) init && $(TF) plan -out=state.tfplan && $(TF) apply state.tfplan

##@ Terraform (dev)

tf-init: ## Inicializa backend remoto y providers de dev
	@test -f $(TF_DEV)/terraform.tfvars || cp $(TF_DEV)/terraform.tfvars.example $(TF_DEV)/terraform.tfvars
	cd $(TF_DEV) && $(TF) init

tf-init-reconfigure: ## Re-inicializa dev tras cambiar backend.tf (no migra state)
	cd $(TF_DEV) && $(TF) init -reconfigure

tf-validate: tf-init ## Valida la config de dev (requiere init)
	cd $(TF_DEV) && $(TF) validate

tf-plan: ## Genera dev.tfplan (no aplica nada)
	cd $(TF_DEV) && $(TF) plan -out=dev.tfplan

tf-apply: ## Aplica dev.tfplan y lo elimina (requiere make tf-plan)
	@test -f $(TF_DEV)/dev.tfplan || { echo 'Falta dev.tfplan: corre make tf-plan' >&2; exit 1; }
	cd $(TF_DEV) && $(TF) apply dev.tfplan && rm -f dev.tfplan

tf-output: ## Muestra bucket, colas y Lambda de dev
	cd $(TF_DEV) && $(TF) output

tf-destroy: ## Destruye dev y descarta el plan (exige CONFIRM=dev)
	@test "$(CONFIRM)" = "dev" || { echo 'Usa: make tf-destroy CONFIRM=dev' >&2; exit 1; }
	cd $(TF_DEV) && $(TF) destroy && rm -f dev.tfplan

##@ Terraform (staging)

tf-init-staging: ## Inicializa backend remoto y providers de staging
	@test -f $(TF_STAGING)/terraform.tfvars || cp $(TF_STAGING)/terraform.tfvars.example $(TF_STAGING)/terraform.tfvars
	cd $(TF_STAGING) && $(TF) init

tf-init-reconfigure-staging: ## Re-inicializa staging tras cambiar backend.tf (no migra state)
	cd $(TF_STAGING) && $(TF) init -reconfigure

tf-validate-staging: tf-init-staging ## Valida la config de staging (requiere init)
	cd $(TF_STAGING) && $(TF) validate

tf-plan-staging: ## Genera staging.tfplan (no aplica nada)
	cd $(TF_STAGING) && $(TF) plan -out=staging.tfplan

tf-apply-staging: ## Aplica staging.tfplan y lo elimina (requiere make tf-plan-staging)
	@test -f $(TF_STAGING)/staging.tfplan || { echo 'Falta staging.tfplan: corre make tf-plan-staging' >&2; exit 1; }
	cd $(TF_STAGING) && $(TF) apply staging.tfplan && rm -f staging.tfplan

tf-output-staging: ## Muestra bucket, colas y Lambda de staging
	cd $(TF_STAGING) && $(TF) output

tf-destroy-staging: ## Destruye staging y descarta el plan (exige CONFIRM=staging)
	@test "$(CONFIRM)" = "staging" || { echo 'Usa: make tf-destroy-staging CONFIRM=staging' >&2; exit 1; }
	cd $(TF_STAGING) && $(TF) destroy && rm -f staging.tfplan

##@ Terraform (prod)

# ⚠️ Laboratorio: prod se opera desde local para montar y desmontar el entorno.
# En un proyecto real, prod solo se aplica desde CI con aprobación y estos
# comandos no existirían o serían break-glass (emergencia auditada).

tf-init-prod: ## Inicializa backend remoto y providers de prod
	@test -f $(TF_PROD)/terraform.tfvars || cp $(TF_PROD)/terraform.tfvars.example $(TF_PROD)/terraform.tfvars
	cd $(TF_PROD) && $(TF) init

tf-init-reconfigure-prod: ## Re-inicializa prod tras cambiar backend.tf (no migra state)
	cd $(TF_PROD) && $(TF) init -reconfigure

tf-validate-prod: tf-init-prod ## Valida la config de prod (requiere init)
	cd $(TF_PROD) && $(TF) validate

tf-plan-prod: ## Genera prod.tfplan (no aplica nada)
	cd $(TF_PROD) && $(TF) plan -out=prod.tfplan

tf-apply-prod: ## Aplica prod.tfplan y lo elimina (laboratorio; requiere make tf-plan-prod)
	@test -f $(TF_PROD)/prod.tfplan || { echo 'Falta prod.tfplan: corre make tf-plan-prod' >&2; exit 1; }
	cd $(TF_PROD) && $(TF) apply prod.tfplan && rm -f prod.tfplan

tf-output-prod: ## Muestra bucket, colas y Lambda de prod
	cd $(TF_PROD) && $(TF) output

tf-destroy-prod: ## Destruye prod y descarta el plan (laboratorio; exige CONFIRM=prod)
	@test "$(CONFIRM)" = "prod" || { echo 'Usa: make tf-destroy-prod CONFIRM=prod' >&2; exit 1; }
	cd $(TF_PROD) && $(TF) destroy && rm -f prod.tfplan

##@ AWS (diagnóstico, solo dev)

aws-doctor: ## Diagnóstico read-only de la Lambda/SQS/SNS de dev (exit 1 si hay fallos)
	@./scripts/aws-doctor.sh

##@ Túnel (Lambda -> backend local)

tunnel-install: ## Instala cloudflared en ~/bin si falta
	@if [ ! -x "$(CLOUDFLARED)" ]; then \
		mkdir -p "$(dir $(CLOUDFLARED))"; \
		echo "Descargando cloudflared $(CLOUDFLARED_VERSION) ($(CF_ARCH))..."; \
		$(CURL) -fsSL -o "$(CLOUDFLARED).tmp" "$(CLOUDFLARED_URL)"; \
		chmod 0755 "$(CLOUDFLARED).tmp"; \
		mv "$(CLOUDFLARED).tmp" "$(CLOUDFLARED)"; \
	fi

tunnel: tunnel-install ## Abre un túnel público al backend local (:8080)
	@curl -fsS -m 2 http://localhost:$(MANAGEMENT_PORT)/actuator/health >/dev/null \
		|| echo "AVISO: el backend no responde en :$(MANAGEMENT_PORT); arranca con make backend."
	@echo "1) Copia la URL https://*.trycloudflare.com que imprime cloudflared."
	@echo "2) Ponla en terraform/environments/dev/terraform.tfvars como backend_api_url (sin '/api': la Lambda añade /api/product-images/...)."
	@echo "3) Corre: make tf-plan && make tf-apply"
	$(CLOUDFLARED) tunnel --url http://localhost:$(API_PORT)

##@ Observabilidad local (Prometheus + Grafana)

backend-obs: ## Arranca el backend con Actuator accesible desde Docker
	MANAGEMENT_ADDRESS=0.0.0.0 $(GRADLE) bootRun

obs-up: ## Levanta Prometheus, Alertmanager, Loki, Alloy y Grafana (stack aparte)
	@mkdir -p logs
	$(OBS_COMPOSE) up -d
	@echo "Grafana:      http://localhost:3000"
	@echo "Prometheus:   http://localhost:9090"
	@echo "Alertmanager: http://localhost:9093"
	@echo "Loki:         http://localhost:3100"
	@echo "Alloy UI:     http://localhost:12345"
	@echo "Mailpit:      http://localhost:8025"

obs-down: ## Detiene el stack de observabilidad (conserva datos)
	$(OBS_COMPOSE) down

obs-reset: ## Borra contenedores y volúmenes de observabilidad
	$(OBS_COMPOSE) down -v

obs-logs: ## Sigue los logs del stack de observabilidad
	$(OBS_COMPOSE) logs -f --tail=100

logs-backend: ## Sigue el archivo JSON de logs que consume Alloy
	@test -f logs/bodegatech.json || { echo "No existe logs/bodegatech.json; arranca el backend primero." >&2; exit 1; }
	@tail -f logs/bodegatech.json | jq -R 'fromjson? // .'

demo-errors: ## Genera 500s de prueba para ver la tasa de 5xx (solo dev)
	@curl -fsS -m 2 http://localhost:8080/docs >/dev/null || { echo "El backend no responde en :8080" >&2; exit 1; }
	@for i in $$(seq 1 60); do curl -s -o /dev/null http://localhost:8080/demo/error; done
	@echo "60 errores 500 generados; espera ~20 s al siguiente scrape."

obs-test-rules: ## Valida y prueba las reglas de Prometheus con promtool
	@docker run --rm --entrypoint promtool \
		-v $(CURDIR)/observability/prometheus:/etc/prometheus:ro \
		prom/prometheus:v3.16.0 check rules /etc/prometheus/alerts.yml
	@docker run --rm --entrypoint promtool \
		-v $(CURDIR)/observability/prometheus:/etc/prometheus:ro \
		prom/prometheus:v3.16.0 test rules /etc/prometheus/tests.yml

##@ Documentación

adr: ## Crea un ADR nuevo: make adr TITLE="Título de la decisión"
	@test -n "$(TITLE)" || { echo 'Falta TITLE="Título de la decisión"' >&2; exit 1; }
	@./scripts/new-adr.sh "$(TITLE)"

docs-check: ## Valida enlaces, índice de docs y numeración de ADR
	python3 scripts/check-docs.py

##@ Todo

build: build-backend build-frontend ## Compila backend y frontend

clean: ## Limpia los artefactos de build (backend y frontend)
	$(GRADLE) clean
	rm -rf $(FRONTEND)/dist $(FRONTEND)/coverage $(FRONTEND)/.angular/cache \
		$(FRONTEND)/playwright-report $(FRONTEND)/test-results
