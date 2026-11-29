# ADR-05: Event-based DORA metrics with integrity rules

**Status:** Accepted · **Requirements:** REQ-F11, REQ-Q06, REQ-D03, REQ-D04

## Context
The earlier prototype derived change failure rate from counters and reported 650%, because repeated observations of the same failed deployment were counted again.

## Decision
- Each deployment is a single event keyed by `namespace/name/podTemplateHash`. Ingestion is idempotent.
- The first terminal status wins: re-sending the same event is a no-op, and a conflicting terminal status is rejected with 409. If duplicates still reach the calculator (for example from an import), they collapse to one deployment and FAILED wins.
- A recovery event links to its failed deployment and records the detection and restoration times.
- A zero denominator yields `null` ("no data"), never 0% or NaN. CFR is bounded to 0–100% by construction.
- Definitions and windows are documented in [dora-definitions.md](../dora-definitions.md) and exported as Prometheus gauges for Grafana.

## Consequences
- T-05 (duplicates count once) and the 650% regression are unit tests.
- Lead time depends on the `commit-time` annotation written by the release workflow. Deployments without it are excluded from lead time but still counted for frequency and CFR.
