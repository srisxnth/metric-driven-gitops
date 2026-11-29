# Developer entry points. `make help` lists them.
.DEFAULT_GOAL := help
SHELL := /bin/bash
FAULT ?= HTTP_ERRORS

help: ## Show targets
	@grep -E '^[a-z-]+:.*##' $(MAKEFILE_LIST) | awk -F':.*## ' '{printf "  %-20s %s\n", $$1, $$2}'

install: ## Install frontend workspace dependencies
	npm ci

verify: test-backend test-frontend ## Everything CI runs locally (no cluster needed)

test-backend: ## Maven verify both Spring Boot services
	mvn -B -q -f cloudcart/backend/pom.xml verify
	mvn -B -q -f release-control-center/backend/pom.xml verify

test-frontend: ## Typecheck, lint, test and build all frontend packages
	npm run typecheck && npm run lint && npm test && npm run build

images: ## Build both container images with the tags the lab overlays expect
	docker build -f cloudcart/Dockerfile -t ghcr.io/srisxnth/cloudcart-backend:v1.2.0 .
	docker build -f release-control-center/Dockerfile -t ghcr.io/srisxnth/release-control-center:v2.0.0 .

compose-up: ## Local lab with docker compose (simulated canary, real Prometheus and Grafana)
	docker compose up --build -d
	@echo "RCC http://localhost:8090  CloudCart http://localhost:8081  Grafana http://localhost:3000"

compose-down: ## Stop the compose lab and drop its volumes
	docker compose down -v

lab-up: ## kind + Argo CD + Argo Rollouts + GitOps root app (pulls images from GHCR)
	./scripts/lab-up.sh

lab-up-local: images ## Same as lab-up but loads locally built images into kind
	LOCAL_IMAGES=true ./scripts/lab-up.sh

lab-down: ## Delete the kind cluster
	./scripts/lab-down.sh

experiment-healthy: ## Healthy candidate: expect promotion to 100%
	./scripts/experiment.sh healthy

experiment-faulty: ## Faulty candidate (FAULT=HTTP_ERRORS|HIGH_LATENCY|TRANSACTION_FAILURE): expect abort
	./scripts/experiment.sh faulty $(FAULT)

evidence: ## Capture the Table 5.1 evidence set from the cluster
	./scripts/capture-evidence.sh manual

.PHONY: help install verify test-backend test-frontend images compose-up compose-down lab-up lab-up-local lab-down experiment-healthy experiment-faulty evidence
