# ADR-04: A purpose-built Release Control Center

**Status:** Accepted · **Requirements:** REQ-F10, REQ-Q07, REQ-S01, REQ-S04

## Context
Operators otherwise need the Argo CD UI, the Argo Rollouts dashboard, Grafana and kubectl to answer a single question: "is this release safe, and what do I do?" None of those tools records who promoted what, or computes delivery metrics.

## Decision
Build a Spring Boot and React service with a **hexagonal core**. Domain logic (state machine, gate evaluator, DORA calculator) depends only on ports. Adapters exist for Kubernetes (fabric8 against the Argo Rollouts CRDs, Argo CD REST, Prometheus HTTP) and for an in-process simulation used on laptops and in tests.

Every action is checked by role (server side), by the state machine (for example, promote after abort returns 409), by an idempotency throttle (a repeat within 5 s returns 429), and is written to an audit log in its own transaction.

## Consequences
- The RCC never moves traffic itself. It asks Argo Rollouts to do so, which keeps one source of truth.
- Simulation mode makes the full UI demoable without a cluster, and the same API tests cover both modes.
- There is one more service to secure. It runs as a non-root distroless image with a namespaced Role limited to rollouts, analysisruns and replicasets.
