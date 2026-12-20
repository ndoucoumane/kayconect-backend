# KayConnect Backend — raccourcis des commandes courantes.
# « make » ou « make help » liste les commandes.

SHELL := /bin/bash
.DEFAULT_GOAL := help

MVN := ./mvnw
COMPOSE := docker compose
PROD_COMPOSE := docker compose -f docker-compose.prod.yml --env-file .env.prod

# Charge .env (s'il existe) dans l'environnement de l'application lancée par Maven.
LOAD_ENV := set -a; [ -f .env ] && . ./.env; set +a;

##@ Développement

.PHONY: env
env: ## Crée .env à partir de .env.example s'il n'existe pas
	@[ -f .env ] && echo ".env existe déjà" || (cp .env.example .env && echo ".env créé depuis .env.example")

.PHONY: up
up: env ## Démarre l'infrastructure locale (PostgreSQL, Mailpit, MinIO)
	$(COMPOSE) up -d --wait

.PHONY: down
down: ## Arrête l'infrastructure locale (données conservées)
	$(COMPOSE) down

.PHONY: run
run: ## Lance le backend (profil dev), infrastructure supposée démarrée
	@$(LOAD_ENV) $(MVN) spring-boot:run

.PHONY: dev
dev: up run ## Démarre l'infrastructure puis le backend : http://localhost:8080/swagger-ui.html

.PHONY: ps
ps: ## État des conteneurs locaux
	$(COMPOSE) ps

.PHONY: logs
logs: ## Journaux de l'infrastructure locale (Ctrl+C pour quitter)
	$(COMPOSE) logs -f

.PHONY: db
db: ## Ouvre psql sur la base locale
	$(COMPOSE) exec postgres sh -c 'psql -U "$$POSTGRES_USER" -d "$$POSTGRES_DB"'

.PHONY: reset
reset: ## Supprime l'infrastructure locale ET ses données (base, fichiers)
	@read -p "Supprimer toutes les données locales (base, MinIO) ? [o/N] " answer && [ "$$answer" = "o" ]
	$(COMPOSE) down -v

##@ Tests et build

.PHONY: test
test: ## Tests unitaires
	$(MVN) test

.PHONY: verify
verify: ## Suite complète : tests unitaires et d'intégration (Docker requis), build propre
	$(MVN) clean verify

.PHONY: it
it: ## Tests d'intégration seulement (ex. : make it IT=RefundIT)
	$(MVN) clean verify -Dtest=NONE -Dsurefire.failIfNoSpecifiedTests=false \
		$(if $(IT),-Dit.test=$(IT) -Dfailsafe.failIfNoSpecifiedTests=false,)

.PHONY: build
build: ## Construit le JAR sans exécuter les tests (target/)
	$(MVN) clean package -DskipTests

.PHONY: clean
clean: ## Supprime target/
	$(MVN) clean

##@ Docker et production

.PHONY: docker-build
docker-build: ## Construit l'image de production (kayconnect-backend:local)
	docker build -t kayconnect-backend:local .

.PHONY: prod-up
prod-up: .env.prod ## Démarre la pile de production (docs/deployment.md)
	$(PROD_COMPOSE) up -d

.PHONY: prod-down
prod-down: .env.prod ## Arrête la pile de production (données conservées)
	$(PROD_COMPOSE) down

.PHONY: prod-ps
prod-ps: .env.prod ## État de la pile de production
	$(PROD_COMPOSE) ps

.PHONY: prod-logs
prod-logs: .env.prod ## Journaux de l'API en production
	$(PROD_COMPOSE) logs -f app

.PHONY: backup
backup: .env.prod ## Sauvegarde immédiate de la base de production
	$(PROD_COMPOSE) exec backup sh -c '. /etc/backup.env && backup.sh'

.env.prod:
	@echo "Fichier .env.prod absent : cp .env.prod.example .env.prod, puis renseigner les secrets." && exit 1

##@ Aide

.PHONY: help
help: ## Liste les commandes
	@awk 'BEGIN {FS = ":.*##"; printf "Usage : make \033[36m<commande>\033[0m\n"} \
		/^[a-zA-Z_.-]+:.*##/ { printf "  \033[36m%-14s\033[0m %s\n", $$1, $$2 } \
		/^##@/ { printf "\n\033[1m%s\033[0m\n", substr($$0, 5) }' $(MAKEFILE_LIST)
