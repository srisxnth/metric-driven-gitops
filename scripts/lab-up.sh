#!/usr/bin/env bash
# One-command lab: kind + ingress-nginx + Argo CD + Argo Rollouts + secrets + the root GitOps application.
# After this, Git is the only way anything changes (ADR-01).
# shellcheck source=lib.sh
source "$(dirname "$0")/lib.sh"
need kind kubectl docker

step "kind cluster '$CLUSTER'"
if ! kind get clusters | grep -qx "$CLUSTER"; then
  kind create cluster --name "$CLUSTER" --image "$KIND_NODE_IMAGE" --config "$ROOT/deploy/kind/cluster.yaml" --wait 120s
fi
kubectl config use-context "kind-$CLUSTER" >/dev/null

step "ingress-nginx $INGRESS_NGINX_VERSION"
kubectl apply -f "https://raw.githubusercontent.com/kubernetes/ingress-nginx/$INGRESS_NGINX_VERSION/deploy/static/provider/kind/deploy.yaml" >/dev/null
kubectl -n ingress-nginx rollout status deploy/ingress-nginx-controller --timeout=180s

step "Argo CD $ARGOCD_VERSION"
kubectl create namespace argocd --dry-run=client -o yaml | kubectl apply -f - >/dev/null
kubectl apply -n argocd --server-side --force-conflicts \
  -f "https://raw.githubusercontent.com/argoproj/argo-cd/$ARGOCD_VERSION/manifests/install.yaml" >/dev/null
# Lab only: serve the UI over plain HTTP behind ingress-nginx.
kubectl -n argocd patch configmap argocd-cmd-params-cm --type merge -p '{"data":{"server.insecure":"true"}}'
kubectl -n argocd rollout restart deploy/argocd-server >/dev/null
kubectl -n argocd rollout status deploy/argocd-server --timeout=240s
kubectl apply -f "$ROOT/deploy/kind/argocd-ingress.yaml" >/dev/null

step "Argo Rollouts $ARGO_ROLLOUTS_VERSION"
kubectl create namespace argo-rollouts --dry-run=client -o yaml | kubectl apply -f - >/dev/null
kubectl apply -n argo-rollouts -f "https://github.com/argoproj/argo-rollouts/releases/download/$ARGO_ROLLOUTS_VERSION/install.yaml" >/dev/null
kubectl -n argo-rollouts rollout status deploy/argo-rollouts --timeout=180s

step "runtime secrets"
"$ROOT/scripts/create-secrets.sh"

if [[ "${LOCAL_IMAGES:-false}" == "true" ]]; then
  step "loading locally built images into kind"
  kind load docker-image --name "$CLUSTER" ghcr.io/srisxnth/cloudcart-backend:v1.2.0 ghcr.io/srisxnth/release-control-center:v2.0.0
fi

step "root application (app-of-apps)"
kubectl apply -f "$ROOT/argocd/project.yaml" -f "$ROOT/argocd/root.yaml" >/dev/null

step "waiting for CloudCart to become Healthy"
for _ in $(seq 1 60); do
  phase=$(kubectl get rollout cloudcart-backend -n default -o jsonpath='{.status.phase}' 2>/dev/null || true)
  [[ "$phase" == "Healthy" ]] && break
  sleep 10
done
[[ "${phase:-}" == "Healthy" ]] || die "rollout not Healthy yet (phase='${phase:-none}'); check: kubectl argo rollouts get rollout cloudcart-backend"

ARGO_PW=$(kubectl -n argocd get secret argocd-initial-admin-secret -o jsonpath='{.data.password}' | base64 -d)
# shellcheck source=/dev/null
source "$ROOT/.lab-credentials"
ok "lab is up"
cat <<INFO

  Add to /etc/hosts:   127.0.0.1 cloudcart.lab.local rcc.lab.local grafana.lab.local argocd.lab.local

  CloudCart            http://cloudcart.lab.local
  Release Control      http://rcc.lab.local        operator / $RCC_OPERATOR_PASSWORD
  Grafana              http://grafana.lab.local    admin / $GRAFANA_PASSWORD
  Argo CD              http://argocd.lab.local     admin / $ARGO_PW

  Next: ./scripts/experiment.sh healthy   |   ./scripts/experiment.sh faulty HTTP_ERRORS
INFO
