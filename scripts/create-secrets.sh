#!/usr/bin/env bash
# Creates the runtime secrets the manifests reference. Secrets never live in Git (REQ-S03).
# Values are generated once and written to .lab-credentials (git-ignored) so you can log in.
# shellcheck source=lib.sh
source "$(dirname "$0")/lib.sh"
need kubectl
CRED="$ROOT/.lab-credentials"
# shellcheck source=/dev/null
if [[ -f "$CRED" ]]; then source "$CRED"; fi
: "${DB_PASSWORD:=$(rand 24)}" "${OPERATOR_TOKEN:=$(rand 32)}" "${RCC_VIEWER_PASSWORD:=$(rand 16)}" \
  "${RCC_OPERATOR_PASSWORD:=$(rand 16)}" "${RCC_INGEST_TOKEN:=$(rand 32)}" "${GRAFANA_PASSWORD:=$(rand 16)}"
ARGOCD_TOKEN="${ARGOCD_TOKEN:-}"

apply_secret() { kubectl create secret generic "$@" --dry-run=client -o yaml | kubectl apply -f - >/dev/null; }
kubectl create namespace monitoring --dry-run=client -o yaml | kubectl apply -f - >/dev/null
apply_secret cloudcart-db -n default --from-literal=username=cloudcart --from-literal=password="$DB_PASSWORD"
apply_secret cloudcart-operator -n default --from-literal=token="$OPERATOR_TOKEN"
apply_secret rcc-credentials -n default --from-literal=viewer-password="$RCC_VIEWER_PASSWORD" \
  --from-literal=operator-password="$RCC_OPERATOR_PASSWORD" --from-literal=ingest-token="$RCC_INGEST_TOKEN" \
  --from-literal=argocd-token="$ARGOCD_TOKEN"
apply_secret grafana-admin -n monitoring --from-literal=admin-user=admin --from-literal=admin-password="$GRAFANA_PASSWORD"

umask 077
cat >"$CRED" <<CREDS
DB_PASSWORD=$DB_PASSWORD
OPERATOR_TOKEN=$OPERATOR_TOKEN
RCC_VIEWER_PASSWORD=$RCC_VIEWER_PASSWORD
RCC_OPERATOR_PASSWORD=$RCC_OPERATOR_PASSWORD
RCC_INGEST_TOKEN=$RCC_INGEST_TOKEN
GRAFANA_PASSWORD=$GRAFANA_PASSWORD
ARGOCD_TOKEN=$ARGOCD_TOKEN
CREDS
ok "secrets applied; credentials saved to .lab-credentials"
