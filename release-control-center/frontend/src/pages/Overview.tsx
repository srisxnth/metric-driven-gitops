import { Link } from "react-router-dom";
import { ArrowUpRight, Boxes, HeartPulse, Rocket, ShieldAlert } from "lucide-react";
import { Badge, Callout, Card, PageHeader, Skeleton, Stat, fmtDuration, fmtNumber, fmtPercent, fmtRelative, shortSha } from "@gitops/design-system";
import { api } from "../api/client";
import { usePoll } from "../api/usePoll";
import { GateTable, PhaseBadge, RevisionPair, StageTrack, TrafficBar } from "../components/RolloutParts";
import { gateMeta } from "../lib/rollout";

export function Overview() {
  const { data, error } = usePoll(api.overview, 3000);

  if (!data) {
    return (
      <>
        <PageHeader title="Overview" description="Release state across the cluster." />
        {error ? <Callout tone="danger">{error.message}</Callout> : (
          <div className="ds-grid ds-grid-4">{[0, 1, 2, 3].map((i) => <div key={i} className="ds-card ds-stat"><Skeleton height={14} width={90} /><Skeleton height={30} width={60} /></div>)}</div>
        )}
      </>
    );
  }

  const primary = data.rollouts[0];
  const c = data.connectivity;
  return (
    <>
      <PageHeader
        title="Overview"
        description={<>Every number on this page is read from the same controller snapshot and the same 7-day event window.</>}
        actions={
          <div className="conn" aria-label="Integration connectivity">
            <span><i style={{ background: c.rolloutController ? "var(--success)" : "var(--danger)" }} />Argo Rollouts</span>
            <span><i style={{ background: c.gitops ? "var(--success)" : "var(--danger)" }} />Argo CD</span>
            <span><i style={{ background: c.prometheus ? "var(--success)" : "var(--warning)" }} />Prometheus</span>
            <Badge dot={false}>{data.clusterLabel}</Badge>
            {c.mode === "SIMULATION" && <Badge tone="warning" dot={false}>Lab simulation</Badge>}
          </div>
        }
      />

      <div className="ds-grid ds-grid-4">
        <Stat icon={<Boxes size={14} />} label="Managed applications" value={data.managedApplications} foot="Argo CD applications in project" />
        <Stat icon={<HeartPulse size={14} />} label="Healthy" value={data.healthyApplications}
          foot={`${data.managedApplications - data.healthyApplications} need attention`} />
        <Stat icon={<Rocket size={14} />} label="Active rollouts" value={data.activeRollouts} foot="Canary currently in flight" />
        <Stat icon={<ShieldAlert size={14} />} label="Aborted / degraded" value={data.abortedRollouts} foot="Stable revision retained" />
      </div>

      {primary && (
        <Card className="section-gap"
          title={<span className="ds-row">{primary.rollout.name} <PhaseBadge phase={primary.rollout.phase} /></span>}
          description={primary.rollout.message ?? undefined}
          actions={<Link to="/delivery" className="ds-btn sm">Open delivery <ArrowUpRight size={14} /></Link>}>
          <div className="ds-stack" style={{ gap: 24 }}>
            <RevisionPair rollout={primary.rollout} />
            <StageTrack stages={primary.rollout.stages} />
            <TrafficBar traffic={primary.rollout.traffic} />
          </div>
        </Card>
      )}

      {primary?.health && (
        <Card className="section-gap" padded={false}
          title={primary.rollout.candidateHash && primary.rollout.candidateHash !== primary.rollout.stableHash ? "Candidate health gates" : "Stable revision health"}
          description={<>Revision-specific queries on <span className="mono">rollouts_pod_template_hash="{primary.health.candidateHash}"</span></>}
          actions={<Badge tone={gateMeta[primary.health.verdict].tone}>{gateMeta[primary.health.verdict].label}</Badge>}>
          <GateTable gates={primary.health.gates} />
        </Card>
      )}

      <div className="ds-grid ds-grid-2 section-gap">
        <Card title="Applications" padded={false} description="Desired state in Git versus observed state in the cluster">
          <table className="ds-table">
            <thead><tr><th>Application</th><th>Sync</th><th>Health</th><th>Revision</th><th className="right">Reconciled</th></tr></thead>
            <tbody>
              {data.applications.map((a) => (
                <tr key={a.name}>
                  <td><div style={{ fontWeight: 500 }}>{a.name}</div><div className="subtle mono" style={{ fontSize: 11 }}>{a.path}</div></td>
                  <td><Badge tone={a.syncStatus === "Synced" ? "success" : "warning"}>{a.syncStatus}</Badge></td>
                  <td><Badge tone={a.healthStatus === "Healthy" ? "success" : a.healthStatus === "Progressing" ? "info" : "danger"}>{a.healthStatus}</Badge></td>
                  <td className="mono">{shortSha(a.syncedRevision)}</td>
                  <td className="right subtle">{fmtRelative(a.reconciledAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
        <Card title="Delivery performance" description="Last 7 days · DORA-style, event based"
          actions={<Link to="/dora" className="ds-btn sm ghost">Details <ArrowUpRight size={14} /></Link>}>
          <div className="ds-grid ds-grid-2" style={{ gap: 20 }}>
            <MiniMetric label="Deployment frequency" value={fmtNumber(data.dora.deploymentFrequencyPerDay, 1)} unit="/day" />
            <MiniMetric label="Change lead time" value={fmtNumber(data.dora.leadTimeMedianHours, 1)} unit="h median" />
            <MiniMetric label="Change failure rate" value={fmtPercent(data.dora.changeFailureRatePercent)}
              unit={`${data.dora.failedDeployments}/${data.dora.deployments}`} />
            <MiniMetric label="Time to recovery" value={fmtDuration(data.dora.meanTimeToRecoveryMinutes)} unit="mean" />
          </div>
        </Card>
      </div>
    </>
  );
}

function MiniMetric({ label, value, unit }: { label: string; value: string; unit: string }) {
  return (
    <div>
      <div className="muted" style={{ fontSize: 13 }}>{label}</div>
      <div style={{ fontSize: 22, fontWeight: 600, letterSpacing: "-0.02em", marginTop: 2 }} className="num">
        {value} <span className="subtle" style={{ fontSize: 12, fontWeight: 500 }}>{unit}</span>
      </div>
    </div>
  );
}
