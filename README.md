# Metric-driven GitOps

Progressive delivery that a release cannot talk its way through. Every CloudCart release is built once, recorded in Git, applied by Argo CD, and shifted to users in five canary steps (10 → 25 → 50 → 75 → 100%). At each step, Prometheus measures **only the candidate's pods** against three gates. If any gate breaches, Argo Rollouts aborts on its own and the stable revision keeps serving. The Release Control Center shows the live rollout, the gate readings and the DORA delivery metrics, and it records every operator action.

| Gate | Threshold | Window | Minimum samples |
|---|---|---|---|
| HTTP success (non-5xx) | **≥ 98%** | 2 min | 30 requests |
| P95 latency | **≤ 500 ms** | 2 min | 30 requests |
| Transaction success | **≥ 97%** | 2 min | 10 orders |

Missing, NaN or too-thin data is **Inconclusive**, which pauses the rollout. It never counts as a pass.

| Progressive delivery | Overview |
|---|---|
| ![Progressive delivery](docs/images/rcc-delivery.png) | ![Overview](docs/images/rcc-overview.png) |
| **DORA metrics** | **CloudCart Fault Lab** |
| ![DORA](docs/images/rcc-dora.png) | ![Fault Lab](docs/images/cloudcart-fault-lab.png) |

---

## What is in the box

| Path | What it is |
|---|---|
| `cloudcart/backend` | Spring Boot 3.2 / Java 21 store API (catalog, orders, inventory, customers) with the **Fault Lab**: `NORMAL`, `HIGH_LATENCY` (2.5 s), `HTTP_ERRORS` (50%), `TRANSACTION_FAILURE`, `CPU_STRESS`, `MEMORY_STRESS`. Faults are bounded, auto-expire, are audited and can be limited to canary pods only. |
| `cloudcart/frontend` | React 18 storefront and operator Fault Lab. |
| `release-control-center/backend` | Spring Boot service with hexagonal ports (`RolloutGateway`, `GitOpsGateway`, `MetricsGateway`) and two adapters each: **Kubernetes** (fabric8 → Argo Rollouts CRDs, Argo CD REST, Prometheus HTTP) and **Simulation** (an in-process rollout model for laptops). It also holds the gate evaluator, rollout state machine, event-based DORA engine and audit log. Security uses role-based HTTP Basic (`VIEWER`, `OPERATOR`, `INGEST`). |
| `release-control-center/frontend` | React 18 console: Overview, Progressive delivery, DORA, Settings, Audit. |
| `packages/design-system` | Shared tokens, components and SVG charts used by both UIs (light and dark themes). |
| `argo-rollouts/` | `Rollout` (canary 10/25/50/75/100, nginx traffic routing) and the `AnalysisTemplate` with revision-scoped PromQL. |
| `kubernetes/` | Kustomize bases and the `lab` overlays that Argo CD syncs. |
| `monitoring/` | Prometheus (pod discovery and labelmap) and Grafana with provisioned *Canary analysis* and *DORA* dashboards. |
| `argocd/` | AppProject `capstone`, an app-of-apps root and four Applications with sync waves. |
| `.github/workflows/` | `ci`, `security`, `release` (GHCR, SBOM, provenance, digest commit) and `e2e-kind` (healthy promote and faulty abort on a throwaway cluster). |
| `scripts/` | `lab-up.sh`, `create-secrets.sh`, `experiment.sh`, `capture-evidence.sh`, `lab-down.sh`. |
| `docs/` | [Deployment guide](docs/DEPLOYMENT.md), [runbook](docs/runbook.md), [traceability](docs/traceability.md), [DORA definitions](docs/dora-definitions.md), [ADRs](docs/adr/). |

## Architecture

```mermaid
flowchart LR
  dev[Developer] -- push --> gh[(GitHub repo)]
  gh -- ci.yml --> ci[Build + test]
  ci -- release.yml --> ghcr[(GHCR image + SBOM + provenance)]
  ci -- commits digest + release annotations --> gh
  gh -- watched by --> argocd[Argo CD]
  argocd -- applies --> rollout[Argo Rollout cloudcart-backend]
  rollout -- stable / canary ReplicaSets --> pods[CloudCart pods]
  ingress[ingress-nginx] -- weight 10..100% --> pods
  prom[Prometheus] -- scrapes pods, keeps rollouts_pod_template_hash --> pods
  rollout -- AnalysisRun every 30s --> prom
  rcc[Release Control Center] -- reads/acts --> rollout
  rcc -- queries gates --> prom
  rcc -- app sync state --> argocd
  rcc -- DORA events --> db[(RCC store)]
  grafana[Grafana] --> prom
```

**Why the gates cannot be masked.** Pods carry the `rollouts-pod-template-hash` label. Prometheus copies it onto every series, and every gate query filters on the candidate's hash. A healthy stable revision at 90% of traffic therefore cannot dilute a failing 10% canary. This is ADR-03.

## Quick start

**Laptop, no Kubernetes (about 3 minutes).** Requires Docker.

```bash
docker compose up --build
```

| | URL | Login |
|---|---|---|
| Release Control Center | http://localhost:8090 | `operator` / `operator` or `viewer` / `viewer` |
| CloudCart (stable) | http://localhost:8081 | Fault Lab token on canary: `local-operator-token` |
| CloudCart (canary) | http://localhost:8082 | |
| Grafana | http://localhost:3000 | anonymous viewer |
| Prometheus | http://localhost:9090 | |

In compose, the RCC runs in **simulation mode**. It drives the canary steps itself, but it scores the canary container's **real** Prometheus series. Activate a fault in the canary's Fault Lab (http://localhost:8082/fault-lab, token `local-operator-token`) and watch the gate breach and abort the rollout.

**Full GitOps lab on kind.** See **[docs/DEPLOYMENT.md](docs/DEPLOYMENT.md)**. In short:

```bash
make lab-up                       # kind + ingress-nginx + Argo CD + Argo Rollouts + secrets + root app
make experiment-healthy           # commit a healthy candidate -> promoted to 100%
make experiment-faulty FAULT=HTTP_ERRORS   # commit a faulty candidate -> AnalysisRun fails -> abort
make evidence                     # capture Table 5.1 evidence into evidence/runs/
```

## Developing

```bash
npm ci && make verify             # both Maven builds + typecheck, lint, test and build for all UIs
mvn -f cloudcart/backend/pom.xml spring-boot:run                  # :8081, H2, fault lab off
RCC_OPERATOR_PASSWORD=operator RCC_VIEWER_PASSWORD=viewer DORA_SEED_DEMO=true \
  mvn -f release-control-center/backend/pom.xml spring-boot:run   # :8090, simulation mode
npm -w release-control-center/frontend run dev                    # :5174 with API proxy
npm -w cloudcart/frontend run dev                                 # :5173 with API proxy
```

## Test coverage of the report's plan

The report's cases T-01 to T-23 map to automated tests, CI jobs or lab evidence, as listed in [docs/traceability.md](docs/traceability.md). Highlights:

- **T-01 to T-04 (gate boundaries):** 98% passes and 97.99% fails; 500 ms passes and 500.1 ms fails; 97% passes and 96.99% fails; no data or NaN is Inconclusive.
- **T-05 (CFR integrity):** duplicate failure events count once, and the change failure rate stays within 0–100%. This fixes the report's 650% regression.
- **T-06 (traffic split):** a 50% weight produces a 50/50 split from one authoritative value.
- **T-07 (state machine):** promotion after an abort is rejected.
- **T-14 to T-16 (release lifecycle):** healthy promotion, automatic abort and recovery are each recorded once.
- **T-18, T-19 and T-22 (operator controls):** a viewer cannot act; fault activation without a token is rejected; repeated clicks are throttled.

## License

MIT. See [LICENSE](LICENSE).
