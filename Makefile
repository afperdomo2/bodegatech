# BodegaTech — comandos de desarrollo
# Uso: make (lista los comandos)

SHELL := /bin/bash
COMPOSE ?= docker compose -f compose.dev.yml
E2E_COMPOSE ?= docker compose -f compose.e2e.yml
GRADLE ?= ./gradlew
PNPM ?= pnpm
TF ?= terraform
CLOUDFLARED ?= $(HOME)/bin/cloudflared
OBS_COMPOSE ?= docker compose -f observability/compose.yml
API_PORT ?= 8080
MANAGEMENT_PORT ?= 8081
FRONTEND := frontend
IMAGE_TAG ?= local
IMAGE_VERSION ?= $(shell git describe --tags --abbrev=0 2>/dev/null | sed 's/^v//')
BACKEND_IMAGE ?= bodegatech-backend:$(IMAGE_TAG)
FRONTEND_IMAGE ?= bodegatech-frontend:$(IMAGE_TAG)
TF_BOOTSTRAP := terraform/bootstrap/state
TF_DEV := terraform/environments/dev
HOST_ARCH := $(shell uname -m)
CF_ARCH := $(if $(filter aarch64 arm64,$(HOST_ARCH)),arm64,amd64)

.DEFAULT_GOAL := help
.PHONY: help setup env up down reset seed logs psql backend build-backend \
	test-backend test-backend-coverage test-class health install frontend build-frontend \
	test-frontend test-e2e e2e-up e2e-down e2e-reset lint format format-check lint-fix build test clean adr hooks \
	config-frontend image-backend image-frontend images \
	tf-fmt tf-validate tf-bootstrap tf-init tf-init-reconfigure tf-plan tf-apply tf-output tf-destroy \
	aws-doctor \
	tunnel-install tunnel \
	obs-up obs-down obs-reset obs-logs backend-obs logs-backend

help: ## Lista los comandos disponibles
	@grep -hE '^[a-zA-Z0-9_-]+:.*?## ' $(MAKEFILE_LIST) \
		| awk 'BEGIN {FS = ":.*?## "}; {printf "  \033[36m%-24s\033[0m %s\n", $$1, $$2}'

# --- Entorno ---

setup: env install up hooks ## Primera vez: .env, dependencias, PostgreSQL y hooks
	@echo "Listo. Completa API_KEY en .env y arranca con: make backend / make frontend"

env: ## Crea .env desde .env.example si no existe
	@test -f .env || cp .env.example .env

hooks: ## Instala los git hooks del repo (core.hooksPath)
	git config core.hooksPath .githooks
	@echo "Hooks instalados desde .githooks/"

# --- Base de datos ---

up: env ## Levanta PostgreSQL
	$(COMPOSE) up -d

down: ## Detiene PostgreSQL (conserva los datos)
	$(COMPOSE) down

reset: ## Borra el volumen de PostgreSQL y lo recrea
	$(COMPOSE) down -v
	$(COMPOSE) up -d

seed: ## Recrea la BD y arranca el backend con datos de ejemplo (borra el volumen)
	$(COMPOSE) down -v
	$(COMPOSE) up -d --wait
	@echo "Arrancando backend: Liquibase aplicará esquema + datos semilla. Ctrl-C para salir."
	$(GRADLE) bootRun

logs: ## Sigue los logs de PostgreSQL
	$(COMPOSE) logs -f postgres

psql: ## Abre psql en la base de datos de desarrollo
	$(COMPOSE) exec postgres sh -c 'psql -U "$$POSTGRES_USER" -d "$$POSTGRES_DB"'

# --- Backend ---

backend: ## Arranca el backend en :8080
	$(GRADLE) bootRun

build-backend: ## Compila el backend sin tests
	$(GRADLE) clean build -x test

health: ## Consulta el health check del backend (puerto de management)
	@curl -fsS http://localhost:$(MANAGEMENT_PORT)/actuator/health && echo

# --- Frontend ---

install: ## Instala las dependencias del frontend
	cd $(FRONTEND) && $(PNPM) install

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

# --- Imágenes Docker (staging/prod) ---

image-backend: ## Construye la imagen del backend (APP_VERSION desde el último tag)
	docker build --build-arg APP_VERSION=$(if $(IMAGE_VERSION),$(IMAGE_VERSION),0.0.0-SNAPSHOT) \
		-t $(BACKEND_IMAGE) .

image-frontend: ## Construye la imagen de la SPA con Nginx
	docker build -t $(FRONTEND_IMAGE) $(FRONTEND)

images: image-backend image-frontend ## Construye ambas imágenes
	@echo "Imágenes: $(BACKEND_IMAGE) y $(FRONTEND_IMAGE)"

# --- Terraform (AWS dev) ---

tf-fmt: ## Formatea todos los .tf y .tfvars
	$(TF) fmt -recursive terraform

tf-validate: tf-init ## Valida la config de dev (requiere init)
	cd $(TF_DEV) && $(TF) validate

tf-bootstrap: ## Crea el bucket S3 del state (una sola vez)
	@test -f $(TF_BOOTSTRAP)/terraform.tfvars || cp $(TF_BOOTSTRAP)/terraform.tfvars.example $(TF_BOOTSTRAP)/terraform.tfvars
	cd $(TF_BOOTSTRAP) && $(TF) init && $(TF) plan -out=state.tfplan && $(TF) apply state.tfplan

tf-init: ## Inicializa backend remoto y providers de dev
	@test -f $(TF_DEV)/terraform.tfvars || cp $(TF_DEV)/terraform.tfvars.example $(TF_DEV)/terraform.tfvars
	cd $(TF_DEV) && $(TF) init

tf-init-reconfigure: ## Re-inicializa dev tras cambiar backend.tf (no migra state)
	cd $(TF_DEV) && $(TF) init -reconfigure

tf-plan: ## Genera dev.tfplan (no aplica nada)
	cd $(TF_DEV) && $(TF) plan -out=dev.tfplan

tf-apply: ## Aplica dev.tfplan (requiere make tf-plan)
	@test -f $(TF_DEV)/dev.tfplan || { echo 'Falta dev.tfplan: corre make tf-plan'; exit 1; }
	cd $(TF_DEV) && $(TF) apply dev.tfplan

tf-output: ## Muestra bucket, colas y Lambda de dev
	cd $(TF_DEV) && $(TF) output

tf-destroy: ## Destruye dev (exige CONFIRM=dev)
	@test "$(CONFIRM)" = "dev" || { echo 'Usa: make tf-destroy CONFIRM=dev'; exit 1; }
	cd $(TF_DEV) && $(TF) destroy

# --- Diagnóstico AWS (solo dev, solo lectura) ---

aws-doctor: ## Diagnóstico read-only de la Lambda/SQS/SNS de dev (no escribe nada)
	@./scripts/aws-doctor.sh || true

# --- Túnel (Lambda -> backend local) ---

tunnel-install: ## Instala cloudflared en ~/bin si falta
	@test -x $(CLOUDFLARED) || { \
		mkdir -p $(dir $(CLOUDFLARED)); \
		echo "Descargando cloudflared ($(CF_ARCH))..."; \
		curl -fsSL -o $(CLOUDFLARED) https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-linux-$(CF_ARCH); \
		chmod +x $(CLOUDFLARED); \
	}

tunnel: tunnel-install ## Abre un túnel público al backend local (:8080)
	@curl -fsS -m 2 http://localhost:$(MANAGEMENT_PORT)/actuator/health >/dev/null \
		|| echo "AVISO: el backend no responde en :$(MANAGEMENT_PORT); arranca con make backend."
	@echo "1) Copia la URL https://*.trycloudflare.com que imprime cloudflared."
	@echo "2) Ponla en terraform/environments/dev/terraform.tfvars como backend_api_url (sin '/api': la Lambda añade /api/product-images/...)."
	@echo "3) Corre: make tf-plan && make tf-apply"
	$(CLOUDFLARED) tunnel --url http://localhost:$(API_PORT)

# --- Observabilidad local (Prometheus + Grafana) ---

backend-obs: ## Arranca el backend con Actuator accesible desde Docker
	MANAGEMENT_ADDRESS=0.0.0.0 $(GRADLE) bootRun

obs-up: ## Levanta Prometheus, Alertmanager, Loki, Alloy y Grafana (stack aparte)
	@mkdir -p logs
	$(OBS_COMPOSE) up -d
	@echo "Grafana:     http://localhost:3000"
	@echo "Prometheus:  http://localhost:9090"
	@echo "Alertmanager: http://localhost:9093"
	@echo "Loki:        http://localhost:3100"
	@echo "Alloy UI:    http://localhost:12345"

logs-backend: ## Sigue el archivo JSON de logs que consume Alloy
	@tail -f logs/bodegatech.json | jq -R 'fromjson? // .'

obs-down: ## Detiene el stack de observabilidad (conserva datos)
	$(OBS_COMPOSE) down

obs-reset: ## Borra contenedores y volúmenes de observabilidad
	$(OBS_COMPOSE) down -v

obs-logs: ## Sigue los logs del stack de observabilidad
	$(OBS_COMPOSE) logs -f --tail=100

# --- Tests ---

test: test-backend test-frontend ## Tests de backend y frontend

test-backend: ## Corre todos los tests del backend (requiere Docker)
	@docker info >/dev/null 2>&1 || { echo 'Docker no está corriendo; los tests de repositorio lo necesitan.'; exit 1; }
	$(GRADLE) test

test-backend-coverage: ## Tests backend + reporte y umbral de cobertura (85/75)
	@docker info >/dev/null 2>&1 || { echo 'Docker no está corriendo; los tests de repositorio lo necesitan.'; exit 1; }
	$(GRADLE) test jacocoTestReport jacocoTestCoverageVerification
	@echo "Cobertura: build/reports/jacoco/test/html/index.html"

test-frontend: ## Corre los tests del frontend (Vitest, sin watch)
	cd $(FRONTEND) && CI=true $(PNPM) test --watch=false

test-frontend-coverage: ## Tests frontend + reporte y umbral de cobertura
	cd $(FRONTEND) && CI=true $(PNPM) test:coverage --watch=false
	@echo "Cobertura: frontend/coverage/index.html"

test-class: ## Un solo test: make test-class TESTS="...Product*"
	@test -n "$(TESTS)" || { echo 'Falta TESTS="com.afperdomo.bodegatech.module.product.*"'; exit 1; }
	$(GRADLE) test --tests "$(TESTS)"

# --- E2E (Playwright + PostgreSQL aislado) ---

e2e-up: ## Levanta PostgreSQL de E2E en :5433
	@docker info >/dev/null 2>&1 || { echo 'Docker no está corriendo.'; exit 1; }
	$(E2E_COMPOSE) up -d --wait

e2e-down: ## Borra el contenedor y el volumen de E2E
	$(E2E_COMPOSE) down -v

e2e-reset: e2e-down e2e-up ## Reinicia la base E2E desde el seed

test-e2e: ## Backend E2E + Playwright (exige :8080 libre)
	./scripts/e2e.sh

# --- Documentación ---

adr: ## Crea un ADR nuevo: make adr TITLE="Título de la decisión"
	@test -n "$(TITLE)" || { echo 'Falta TITLE="Título de la decisión"'; exit 1; }
	@./scripts/new-adr.sh "$(TITLE)"

# --- Todo ---

build: build-backend build-frontend ## Compila backend y frontend

clean: ## Limpia los artefactos de build
	$(GRADLE) clean
	rm -rf $(FRONTEND)/dist
