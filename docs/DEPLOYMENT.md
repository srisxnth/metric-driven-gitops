# Deployment guide

This guide takes you from a fresh clone to a running GitOps lab with a live canary. Allow about 30 minutes, most of it waiting for images and pods.

There are two paths:

- **Path A: docker compose.** Ten minutes, no Kubernetes. Use this to demo the UI, gates and fault injection if anything goes wrong with the cluster.
- **Path B: kind with Argo CD and Argo Rollouts.** The real GitOps loop from the report. Use this for the evidence.

---

## 0. Prerequisites

| Tool | Version used | Check |
|---|---|---|
| Docker Desktop or Docker Engine | 24+ (give it **6 GB RAM**, 4 CPUs) | `docker info` |
| kind | 0.24+ | `kind version` |
| kubectl | 1.30+ | `kubectl version --client` |
| kubectl-argo-rollouts plugin (optional, nicer output) | 1.7.x | `kubectl argo rollouts version` |
| git, make, bash | any | |

On Windows, run everything from **WSL2 (Ubuntu)** with Docker Desktop's WSL integration turned on.

Install commands for macOS (Homebrew) and Linux:

```bash
brew install kind kubectl argoproj/tap/kubectl-argo-rollouts     # macOS
# Linux:
curl -Lo ./kind https://kind.sigs.k8s.io/dl/v0.24.0/kind-linux-amd64 && chmod +x kind && sudo mv kind /usr/local/bin/
curl -LO "https://dl.k8s.io/release/v1.31.2/bin/linux/amd64/kubectl" && chmod +x kubectl && sudo mv kubectl /usr/local/bin/
```

```bash
git clone https://github.com/srisxnth/metric-driven-gitops.git
cd metric-driven-gitops
```

---

## Path A: docker compose (fallback demo)

```bash
docker compose up --build -d
docker compose ps            # wait until cloudcart-* and release-control-center are "running"
```

Open http://localhost:8090 and sign in as `operator` / `operator`. A canary starts automatically and moves through 10/25/50/75/100%, scored against the canary container's real metrics.

To show a failure:

1. In the RCC, open **Progressive delivery**. If the last candidate has finished, click **Sync new candidate**.
2. In another tab, open the canary's Fault Lab at http://localhost:8082/fault-lab, enter the operator token `local-operator-token`, and activate **HTTP_ERRORS**. Only the canary container has the Fault Lab enabled.
3. Within one or two analysis intervals the HTTP success gate drops below 98% and the rollout **aborts** automatically. The stable revision is kept, and DORA records the failure and the recovery.
4. Click **Reset** in the Fault Lab to restore NORMAL, then **Retry** or **Sync new candidate** in the RCC.

Grafana at http://localhost:3000 shows the same series under *Release safety → CloudCart · Canary analysis*.

To stop: `docker compose down -v`.

---

## Path B: the full GitOps lab on kind

### B1. Make sure images exist

The overlays deploy images from GHCR (`ghcr.io/srisxnth/cloudcart-backend` and `ghcr.io/srisxnth/release-control-center`). They are built by the **release** workflow after **ci** passes on `main`.

1. Open **GitHub → Actions** and check that `ci` and then `release` are green on the latest commit. If `release` has not run, open it and click **Run workflow**.
2. The release job commits the new image **digests** into `kubernetes/overlays/lab/*/kustomization.yaml`, with a message like `release: cloudcart abc1234 [skip ci]`. Pull it with `git pull`.
3. **Make the two packages public**, so kind can pull them without credentials: on GitHub open **your profile → Packages → cloudcart-backend → Package settings → Change visibility → Public**. Repeat for `release-control-center`.

   If you would rather keep them private, create a pull secret after B2 and patch the service accounts:

   ```bash
   kubectl create secret docker-registry ghcr -n default --docker-server=ghcr.io \
     --docker-username=<github-user> --docker-password=<PAT with read:packages>
   kubectl patch serviceaccount cloudcart-backend -n default -p '{"imagePullSecrets":[{"name":"ghcr"}]}'
   kubectl patch serviceaccount release-control-center -n default -p '{"imagePullSecrets":[{"name":"ghcr"}]}'
   ```

**No GitHub images? Build locally instead.** Run `make lab-up-local` in B2. It builds both images with the bootstrap tags (`v1.2.0` and `v2.0.0`) and loads them into kind. This only works while the overlays still reference those tags, so if the release workflow has already committed digests, use the GHCR images.

### B2. Bring the lab up

```bash
make lab-up          # or: make lab-up-local
```

The script is idempotent, so you can re-run it. It does the following:

1. Creates the kind cluster `gitops-lab` (ports 80 and 443 mapped to your machine).
2. Installs ingress-nginx, Argo CD (UI over HTTP for the lab) and the Argo Rollouts controller, all pinned in `scripts/versions.env`.
3. Generates random runtime secrets (`cloudcart-db`, `cloudcart-operator`, `rcc-credentials`, `grafana-admin`) and saves them to `.lab-credentials`, which is git-ignored.
4. Applies **only** `argocd/project.yaml` and `argocd/root.yaml`. Argo CD then syncs everything else from Git, in waves: monitoring → cloudcart → release-control-center → store-traffic.
5. Waits for the `cloudcart-backend` Rollout to become Healthy, then prints the URLs and logins.

Add the hostnames once:

```bash
echo "127.0.0.1 cloudcart.lab.local rcc.lab.local grafana.lab.local argocd.lab.local" | sudo tee -a /etc/hosts
```

On Windows with WSL2, also add that line to `C:\Windows\System32\drivers\etc\hosts`.

| | URL | Login |
|---|---|---|
| Argo CD | http://argocd.lab.local | `admin` / printed by `lab-up` |
| Release Control Center | http://rcc.lab.local | `operator` / see `.lab-credentials` |
| CloudCart | http://cloudcart.lab.local | Fault Lab token: `OPERATOR_TOKEN` in `.lab-credentials` |
| Grafana | http://grafana.lab.local | anonymous, or `admin` / `GRAFANA_PASSWORD` |

**Sanity checks:**

```bash
kubectl get applications -n argocd                       # all Synced / Healthy
kubectl argo rollouts get rollout cloudcart-backend      # Status: Healthy, 4 pods, stable revision
kubectl get pods -n monitoring                           # prometheus + grafana Running
```

### B3. Experiment 1: a healthy candidate is promoted

```bash
make experiment-healthy
```

This commits a change to `kubernetes/overlays/lab/cloudcart/release.yaml` (new commit identity, fault `NORMAL`) and pushes it. Argo CD syncs it, and Argo Rollouts creates the candidate ReplicaSet. It then goes through each step in turn:

```
setWeight 10 → pause 90s → 25 → pause → 50 → pause → 75 → pause → 100
```

The AnalysisRun measures the candidate every 30 s in the background. Watch it in the RCC (*Progressive delivery*), in the Argo CD UI, or with `kubectl argo rollouts get rollout cloudcart-backend -w`. The full run takes about 8 minutes. Evidence is written to `evidence/runs/<time>-healthy-NORMAL/`.

### B4. Experiment 2: a faulty candidate is aborted

```bash
make experiment-faulty FAULT=HTTP_ERRORS      # or HIGH_LATENCY, TRANSACTION_FAILURE
```

The candidate pods start with the fault already active. The Fault Lab scope is `CANARY_ONLY`, so stable pods are never affected. At the 10% step the HTTP success gate drops to about 50%, the AnalysisRun becomes **Failed**, and Argo Rollouts **aborts**: traffic returns to stable within seconds. The RCC records a failed deployment and an open recovery, and closes the recovery once stable is healthy, which gives the MTTR. The script then commits `startup-fault: NORMAL` again so Git matches the running stable revision.

### B5. Demo through the UI instead of make

In the RCC, *Progressive delivery* shows the stage track, live gate readings and AnalysisRuns. Operators can **Promote**, **Pause**, **Resume**, **Abort** or **Retry**. Each action asks for confirmation, is checked against the state machine, is throttled against double clicks, and is written to *Audit*.

### B6. Tear down

```bash
make lab-down        # deletes the kind cluster; .lab-credentials is kept for the next run
```

---

## Troubleshooting

| Symptom | Cause and fix |
|---|---|
| Pods stuck in `ImagePullBackOff` | GHCR packages are private. Follow B1 step 3, or use `make lab-up-local`. |
| Rollout stays `Paused` with *Inconclusive* | There is not enough candidate traffic yet. Check that the `store-traffic` app is Healthy (`kubectl get pods -l app=load-generator`). Analysis needs at least 30 requests and 10 orders per 2 minutes. |
| AnalysisRun `Error` | Prometheus is unreachable. Run `kubectl -n monitoring get pods` and check the address in `argo-rollouts/analysis-template.yaml`. |
| `*.lab.local` does not resolve | Add the hosts line from B2. Ports 80 and 443 must be free on your machine. |
| Argo CD shows `OutOfSync` on the ingress | This is expected while a canary runs, because Rollouts edits the canary weight. The difference is ignored in `argocd/apps/cloudcart.yaml`. |
| The release workflow cannot push | Go to *Settings → Actions → General → Workflow permissions* and select **Read and write permissions**. |
| RCC login fails | Use the passwords in `.lab-credentials` (`RCC_OPERATOR_PASSWORD`), not `operator`. |

## What changes what (GitOps rules)

- **CI never touches the cluster.** It only writes Git (ADR-01).
- **Only Argo CD applies manifests**, so manual `kubectl` edits to managed resources are reverted (self-heal).
- **Only Argo Rollouts moves traffic.** The RCC asks it to promote, abort or retry; it never edits weights itself.
- **Secrets are never in Git.** They are created by `scripts/create-secrets.sh` (REQ-S02).
