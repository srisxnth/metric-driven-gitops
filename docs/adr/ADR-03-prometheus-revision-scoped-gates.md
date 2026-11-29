# ADR-03: Prometheus gates scoped to the candidate revision

**Status:** Accepted · **Requirements:** REQ-F06, REQ-Q01–Q03, REQ-OP02, REQ-I02

## Context
Aggregate service metrics let a healthy stable revision (90% of traffic) hide a failing canary (10%). A gate that treats "no data" as success promotes blind.

## Decision
- Prometheus keeps the pod label `rollouts_pod_template_hash`. Every gate query filters on the candidate's hash, which comes from `podTemplateHashValue: Latest`.
- Each ratio is returned only when the window holds enough samples (`and on() … >= 30` requests or `>= 10` orders).
- The conditions require `len(result) > 0 && !isNaN(result[0])`. An empty or NaN result matches neither the success nor the failure condition, so it is **Inconclusive** and the rollout pauses.
- Boundaries are inclusive: 98% passes, 500 ms passes, 97% passes.
- The RCC evaluates the same queries with the same thresholds (`GateEvaluator`, `CandidateQueries`), and CI checks that both copies agree.

## Consequences
- T-01 to T-04 are deterministic unit tests of the evaluator.
- A Prometheus outage cannot promote a release (T-17). After `consecutiveErrorLimit` failures the run errors and the rollout aborts.
