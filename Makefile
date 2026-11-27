# BodegaTech — comandos de desarrollo
# Uso: make (lista los comandos)

SHELL := /bin/bash
COMPOSE ?= docker compose -f compose.dev.yml
GRADLE ?= ./gradlew
PNPM ?= pnpm
FRONTEND := frontend

.DEFAULT_GOAL := help
.PHONY: help setup env up down reset logs psql backend build-backend \
	test-backend test-class health install frontend build-frontend \
	test-frontend lint format build test clean

help: ## Lista los comandos disponibles
	@grep -hE '^[a-zA-Z0-9_-]+:.*?## ' $(MAKEFILE_LIST) \
		| awk 'BEGIN {FS = ":.*?## "}; {printf "  \033[36m%-16s\033[0m %s\n", $$1, $$2}'

# --- Entorno ---

setup: env install up ## Primera vez: .env, dependencias y PostgreSQL
	@echo "Listo. Completa API_KEY en .env y arranca con: make backend / make frontend"

env: ## Crea .env desde .env.example si no existe
	@test -f .env || cp .env.example .env

# --- Base de datos ---

up: env ## Levanta PostgreSQL
	$(COMPOSE) up -d

down: ## Detiene PostgreSQL (conserva los datos)
	$(COMPOSE) down

reset: ## Borra el volumen de PostgreSQL y lo recrea
	$(COMPOSE) down -v
	$(COMPOSE) up -d

logs: ## Sigue los logs de PostgreSQL
	$(COMPOSE) logs -f postgres

psql: ## Abre psql en la base de datos de desarrollo
	$(COMPOSE) exec postgres sh -c 'psql -U "$$POSTGRES_USER" -d "$$POSTGRES_DB"'

# --- Backend ---

backend: ## Arranca el backend en :8080
	$(GRADLE) bootRun

build-backend: ## Compila el backend sin tests
	$(GRADLE) clean build -x test

test-backend: ## Corre todos los tests del backend (requiere Docker)
	$(GRADLE) test

test-class: ## Un solo test: make test-class TESTS="...Product*"
	@test -n "$(TESTS)" || { echo 'Falta TESTS="com.afperdomo.bodegatech.module.product.*"'; exit 1; }
	$(GRADLE) test --tests "$(TESTS)"

health: ## Consulta el health check del backend
	@curl -fsS http://localhost:8080/actuator/health && echo

# --- Frontend ---

install: ## Instala las dependencias del frontend
	cd $(FRONTEND) && $(PNPM) install

frontend: ## Arranca el frontend en :4200
	cd $(FRONTEND) && $(PNPM) start

build-frontend: ## Lint + build del frontend
	cd $(FRONTEND) && $(PNPM) build

test-frontend: ## Corre los tests del frontend (Vitest)
	cd $(FRONTEND) && $(PNPM) test

lint: ## ESLint del frontend (sin corregir)
	cd $(FRONTEND) && $(PNPM) lint

format: ## ESLint del frontend con --fix
	cd $(FRONTEND) && $(PNPM) lint:fix

# --- Todo ---

build: build-backend build-frontend ## Compila backend y frontend
test: test-backend test-frontend ## Tests de backend y frontend

clean: ## Limpia los artefactos de build
	$(GRADLE) clean
	rm -rf $(FRONTEND)/dist
