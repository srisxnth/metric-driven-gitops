# Security

- **Secrets** are never committed. Runtime secrets are created by `scripts/create-secrets.sh`; CI uses only `GITHUB_TOKEN`. `security.yml` runs gitleaks on every push and Trivy (dependencies and IaC) weekly.
- **Images** are multi-stage distroless `java21:nonroot`, run as non-root with a read-only root filesystem and all capabilities dropped. They are published with an SBOM and SLSA build provenance, and the GitOps overlays reference them **by digest**.
- **Release Control Center** has stateless HTTP Basic authentication with server-side roles: `VIEWER` reads, `OPERATOR` acts, `INGEST` posts events. It sends CSP and other security headers, and every privileged request is audited. Its Kubernetes Role is namespaced and limited to rollouts, analysisruns and replicasets.
- **Fault Lab** is disabled unless `FAULT_LAB_ENABLED=true`. In the cluster it is scoped to canary pods. It requires an operator token compared in constant time, is bounded in duration, CPU threads and memory, and is audited.
- **Network**: a NetworkPolicy allows only CloudCart pods to reach the PostgreSQL database.

Report a vulnerability privately through GitHub Security Advisories on this repository.
