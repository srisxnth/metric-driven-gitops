#!/usr/bin/env bash
# Captures the evidence set from report Table 5.1 into evidence/runs/<utc-timestamp>-<label>/.
# shellcheck source=lib.sh
source "$(dirname "$0")/lib.sh"
need kubectl
LABEL="${1:-manual}"
OUT="$ROOT/evidence/runs/$(date -u +%Y%m%dT%H%M%SZ)-$LABEL"
mkdir -p "$OUT"
NS=default
step "capturing evidence into ${OUT#"$ROOT"/}"
kubectl get rollout cloudcart-backend -n $NS -o yaml                  >"$OUT/rollout.yaml"
kubectl get analysisrun -n $NS -o yaml                                >"$OUT/analysisruns.yaml"
kubectl get replicasets -n $NS -l app=cloudcart-backend -o wide        >"$OUT/replicasets.txt"
kubectl get events -n $NS --sort-by=.lastTimestamp                    >"$OUT/events.txt"
kubectl get applications -n argocd -o wide                            >"$OUT/argocd-applications.txt" 2>/dev/null || true
if kubectl argo rollouts version >/dev/null 2>&1; then
  kubectl argo rollouts get rollout cloudcart-backend -n $NS --no-color >"$OUT/rollout-tree.txt" || true
fi
# Gate measurements straight from Prometheus, using the same queries as the AnalysisTemplate.
kubectl get analysisrun -n $NS -o jsonpath='{range .items[*]}{.metadata.name}{"\t"}{.status.phase}{"\t"}{range .status.metricResults[*]}{.name}={.phase}({.measurements[-1:].value}) {end}{"\n"}{end}' \
  >"$OUT/gate-summary.tsv"
git -C "$ROOT" log -5 --format='%h %cI %s' >"$OUT/git-log.txt"
ok "evidence written to ${OUT#"$ROOT"/}"
