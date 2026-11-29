# ADR-02: Canary with five weighted steps, not blue/green or big-bang

**Status:** Accepted · **Requirements:** REQ-F05, REQ-OP01, REQ-Q04

## Context
Blue/green exposes 100% of users to a bad revision at the moment of switchover. A big-bang deploy has no measurement window at all.

## Decision
Use an Argo Rollouts canary with `setWeight` 10 → 25 → 50 → 75 → 100, a 90 s pause after each step, ingress-nginx traffic routing, and `canaryService` and `stableService` so both revisions are addressable. Pods are labelled `role=canary|stable` through `canaryMetadata` and `stableMetadata`.

## Consequences
- The blast radius of a bad release is bounded by the weight at the time of detection, usually 10%.
- Two revisions run at the same time, so database changes must be backward compatible (expand/contract, REQ-OP03).
- At low weights, the canary needs steady traffic to collect enough samples. The lab runs a k6 traffic generator at 20 rps.
