# Traceability: objectives → requirements → implementation → verification

Test IDs follow report §6.2 and Tables 6.2 and 6.3. **Unit** and **API** tests run in `ci.yml` on every push. **E2E** checks run in `e2e-kind.yml` and `scripts/experiment.sh`, and their output lands in `evidence/runs/`.

## Objectives

| Objective | Requirements | Implementation | Verification |
|---|---|---|---|
| **O1** Representative CloudCart workload with fault controls | REQ-F01, F02, F07, D01, I01 | `cloudcart/backend` (`api/`, `service/OrderService`, `fault/`), `cloudcart/frontend` | T-08, T-09, T-10, T-11, T-23 |
| **O2** Automated build and GitOps delivery | REQ-F03, F04, Q08, S02 | `.github/workflows/ci.yml`, `release.yml`, `kubernetes/overlays/lab`, `argocd/` | T-12, T-20 |
| **O3** Staged canary with health gates | REQ-F05, F06, Q01–Q03, OP01, OP02 | `argo-rollouts/rollout.yaml`, `analysis-template.yaml`, `rcc …/analysis/` | T-01 to T-04, T-06, T-13, T-14, T-17, T-21 |
| **O4** Detect a breached gate and restore stable | REQ-F07–F09, Q04, OP03, S03 | Fault Lab `CANARY_ONLY` scope, AnalysisTemplate failure conditions, `ReleaseTracker` recovery | T-15, T-16, T-23 |
| **O5** Rollout and delivery visibility | REQ-F10, F11, Q05–Q07, S01, S04, D03–D05 | `release-control-center/*`, `monitoring/grafana/dashboards` | T-05, T-07, T-18, T-19, T-22 |

## Test cases

| ID | Case | Where | Type |
|---|---|---|---|
| T-01 | HTTP success 98% passes, 97.99% fails | `GateEvaluatorTest` | Unit |
| T-02 | P95 500 ms passes, 500.1 ms fails | `GateEvaluatorTest` | Unit |
| T-03 | Transaction success 97% passes, 96.99% fails | `GateEvaluatorTest` | Unit |
| T-04 | Missing samples, NaN or Inf are Inconclusive, never a pass | `GateEvaluatorTest` (parameterised), AnalysisTemplate `len(result)>0 && !isNaN` | Unit + config |
| T-05 | Duplicate failure events count once; CFR within 0–100% | `DoraCalculatorTest` | Unit |
| T-06 | 50% weight gives a 50/50 split from one value | `RolloutDomainTest` | Unit |
| T-07 | Promote after abort is rejected | `RolloutDomainTest`, `ReleaseControlApiTest` (409) | Unit + API |
| T-08 | NORMAL restored after CPU or memory stress | `FaultControllerTest` | Unit |
| T-09 | Store dashboard and data load | `CloudCartApiIntegrationTest` (dashboard, products), CloudCart UI | API + visual |
| T-10 | Valid order commits and decrements inventory once; a failed transaction leaves inventory unchanged | `CloudCartApiIntegrationTest` | API |
| T-11 | Fault modes are listed; HTTP_ERRORS fails about 50%; reset restores NORMAL | `CloudCartApiIntegrationTest` | API |
| T-12 | Push → CI → image digest committed → Argo CD sync | `ci.yml`, `release.yml`, Argo CD history | E2E (lab) |
| T-13 | A normal canary is evaluated and shown | RCC *Progressive delivery* gate table, `ReleaseControlApiTest` | API + visual |
| T-14 | A healthy candidate completes to 100% | `ReleaseTrackerTest` (simulated), `e2e-kind.yml` step *Healthy candidate is promoted* | Unit + E2E |
| T-15 | A faulty candidate aborts automatically | `ReleaseTrackerTest`, `e2e-kind.yml` step *Faulty candidate is aborted* | Unit + E2E |
| T-16 | The stable version serves after recovery | `ReleaseTrackerTest` (recovery closed), `GET /api/v1/release` on the stable service | Unit + E2E |
| T-17 | Prometheus unreachable or no data gives the safe state | `GateEvaluatorTest` (no data), `PrometheusClient` (timeout, error or empty vector gives null, so INCONCLUSIVE), AnalysisTemplate `consecutiveErrorLimit` | Unit + config |
| T-18 | Unauthorised action rejected and not executed | `ReleaseControlApiTest` (viewer gets 403) | API |
| T-19 | Fault activation without an operator token rejected | `CloudCartApiIntegrationTest` (401) | API |
| T-20 | No secrets in source or images | `security.yml` (gitleaks, Trivy), `create-secrets.sh` | CI |
| T-21 | Metrics cannot be spoofed by a wrong target | Revision-scoped PromQL (hash label is set by Kubernetes service discovery, not by the app) and a fixed in-cluster Prometheus address in the template | Design + config |
| T-22 | A duplicate action within 5 s is throttled | `ReleaseControlApiTest` (429) | API |
| T-23 | Faults are bounded and auto-reset when expired | `FaultControllerTest` | Unit |

## Quality requirements

| Req | Target | Mechanism |
|---|---|---|
| REQ-Q01 | HTTP success ≥ 98% | `http-success` metric, `GatePolicy.httpSuccessMinPercent` |
| REQ-Q02 | P95 ≤ 500 ms | `p95-latency` metric, Micrometer histogram with SLO buckets |
| REQ-Q03 | Transaction success ≥ 97% | `transaction-success` metric, `cloudcart_orders_total{outcome}` |
| REQ-Q04 | Abort, then restore stable | `failureLimit: 1`, Rollouts abort, `ReleaseTracker` recovery |
| REQ-Q05 | Metric source, unit and label are documented | Gate table shows the PromQL; Grafana panel descriptions |
| REQ-Q06 | No duplicate terminal deployment | `DoraService.record` (409), deployment id `ns/name/hash` |
| REQ-Q07 | Operator identifies the candidate and the action | RCC revision pair, stage track, confirm dialogs |
| REQ-Q08 | Rebuild from locked dependencies | `package-lock.json`, pinned Maven plugins, pinned image tags, `versions.env` |
| REQ-Q09 | Defined observation window | 2 m window, 30 s interval, 90 s pause per step |
