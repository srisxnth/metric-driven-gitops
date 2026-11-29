#!/usr/bin/env bash
# Runs the report's two release experiments through Git (Chapter 5):
#   ./scripts/experiment.sh healthy                 -> candidate passes every gate and is promoted to 100%
#   ./scripts/experiment.sh faulty HTTP_ERRORS      -> canary pods start in fault mode, analysis fails, rollout aborts
# Faults: HIGH_LATENCY | HTTP_ERRORS | TRANSACTION_FAILURE.  The change is a commit to release.yaml, so Argo CD
# applies it exactly like a real release (no kubectl edits; ADR-01). Evidence lands in evidence/runs/<timestamp>/.
# shellcheck source=lib.sh
source "$(dirname "$0")/lib.sh"
need git kubectl
KIND="${1:-}"; FAULT="${2:-HTTP_ERRORS}"
[[ "$KIND" == healthy || "$KIND" == faulty ]] || die "usage: $0 healthy | faulty [HIGH_LATENCY|HTTP_ERRORS|TRANSACTION_FAILURE]"
[[ "$KIND" == healthy ]] && FAULT=NORMAL
RELEASE="$ROOT/kubernetes/overlays/lab/cloudcart/release.yaml"
SHA=$(git -C "$ROOT" rev-parse --short=12 HEAD)
NOW=$(date -u +%Y-%m-%dT%H:%M:%SZ)
MARK="exp-$(date -u +%H%M%S)"

step "desired state: $KIND candidate ($FAULT), marker $MARK"
sed -i.bak \
  -e "s|release.gitops.io/commit-sha: .*|release.gitops.io/commit-sha: $SHA-$MARK|" \
  -e "s|release.gitops.io/commit-time: .*|release.gitops.io/commit-time: \"$NOW\"|" \
  -e "s|lab.gitops.io/startup-fault: .*|lab.gitops.io/startup-fault: $FAULT|" "$RELEASE" && rm -f "$RELEASE.bak"
git -C "$ROOT" add "$RELEASE"
git -C "$ROOT" commit -q -m "lab: $KIND candidate experiment ($FAULT)"
git -C "$ROOT" push -q origin HEAD
ok "pushed $(git -C "$ROOT" rev-parse --short HEAD); asking Argo CD to refresh"
kubectl -n argocd annotate application cloudcart argocd.argoproj.io/refresh=hard --overwrite >/dev/null

step "watching rollout (Ctrl-C stops watching, not the rollout)"
deadline=$(( $(date +%s) + 1200 ))
while (( $(date +%s) < deadline )); do
  phase=$(kubectl get rollout cloudcart-backend -n default -o jsonpath='{.status.phase}')
  weight=$(kubectl get rollout cloudcart-backend -n default -o jsonpath='{.status.canary.weights.canary.weight}' 2>/dev/null || echo 0)
  aborted=$(kubectl get rollout cloudcart-backend -n default -o jsonpath='{.status.abort}' 2>/dev/null || true)
  printf '  %s  phase=%-12s canary=%s%%%s\n' "$(date +%H:%M:%S)" "$phase" "${weight:-0}" "${aborted:+  (aborted)}"
  if [[ "$aborted" == "true" ]]; then break; fi
  [[ "$phase" == Progressing || "$phase" == Paused ]] && started=1
  if [[ -n "${started:-}" && "$phase" == "Healthy" ]]; then break; fi
  sleep 15
done
"$ROOT/scripts/capture-evidence.sh" "$KIND-$FAULT"

if [[ "$KIND" == faulty ]]; then
  step "restoring desired state to NORMAL so Git matches the stable revision"
  sed -i.bak -e "s|lab.gitops.io/startup-fault: .*|lab.gitops.io/startup-fault: NORMAL|" "$RELEASE" && rm -f "$RELEASE.bak"
  git -C "$ROOT" commit -qam "lab: reset after faulty experiment" && git -C "$ROOT" push -q origin HEAD
fi
