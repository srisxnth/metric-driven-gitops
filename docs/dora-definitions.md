# DORA metric definitions

All four metrics are computed by `DoraCalculator` from deployment and recovery **events** (ADR-05) over a rolling window. The default window is 7 days and the API takes `?days=`.

| Metric | Definition | Unit | Empty window |
|---|---|---|---|
| Deployment frequency | Deployments that reached a terminal state (SUCCEEDED or FAILED) in the window, divided by the window length in days | per day | 0 |
| Lead time for changes | Median of `promotedAt − commitTime` over SUCCEEDED deployments that have a commit time | hours | null |
| Change failure rate | FAILED ÷ (SUCCEEDED + FAILED) × 100, bounded to 0–100% | percent | null |
| Time to restore | Mean of `restoredAt − detectedAt` over closed recoveries | minutes | null |

**Event sources**

- **Kubernetes mode.** `ReleaseTracker` watches the Rollout every 5 s. A new pod-template hash opens a deployment, `status.abort=true` marks it FAILED and opens a recovery, a Healthy stable revision closes the recovery, and a promotion to 100% marks the deployment SUCCEEDED. The commit SHA, commit time and version come from the `release.gitops.io/*` pod-template annotations written by CI.
- **External.** `POST /api/v1/events/deployments` and `POST /api/v1/events/recoveries` (role `INGEST`) accept events from other pipelines with the same idempotency rules.

**Worked example** (unit test `DoraCalculatorTest`, report §7.4): 15 terminal deployments in the window give **2.0/day** (Elite). A median commit-to-promotion time of 2 h gives **2.0 h**. One failure in 15 gives a CFR of **6.67%**. Recoveries averaging 12.4 min give an MTTR of **12.4 min**. Separate tests cover T-05 (a duplicate failure counts once, so 1 of 2 is 50%) and the 650% regression (CFR is capped at 100%).
