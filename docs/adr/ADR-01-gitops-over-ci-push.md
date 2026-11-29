# ADR-01: GitOps reconciliation, not CI pushing to the cluster

**Status:** Accepted · **Requirements:** REQ-F03, REQ-F04, REQ-S02

## Context
A pipeline that runs `kubectl apply` needs cluster credentials in CI, leaves no reviewable record of the desired state, and drifts as soon as someone edits the cluster by hand.

## Decision
CI builds, tests and publishes an immutable image, then **commits the image digest and the release identity** to `kubernetes/overlays/lab/cloudcart`. Argo CD is the only actor that applies manifests. It runs automated sync with `prune` and `selfHeal`.

## Consequences
- The cluster state is always one Git commit, and rollback means `git revert`.
- CI holds no cluster credentials. Its only write permission is to the repository and GHCR.
- Release latency includes the Argo CD poll interval (≤ 3 min, or immediately after a hard refresh). Lead time accounts for this.
- Argo Rollouts' live canary-weight edits on the ingress are excluded from drift detection with `ignoreDifferences`.
