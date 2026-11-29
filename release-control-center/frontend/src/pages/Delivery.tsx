import { PlayCircle } from "lucide-react";
import { Badge, Button, Callout, Card, Empty, KeyValue, PageHeader, Skeleton, fmtRelative, fmtTime, useToast } from "@gitops/design-system";
import { api } from "../api/client";
import { usePoll } from "../api/usePoll";
import { ActionBar } from "../components/ActionBar";
import { GateTable, PhaseBadge, RevisionPair, StageTrack, TrafficBar } from "../components/RolloutParts";
import { gateMeta } from "../lib/rollout";
import { useAuth } from "../auth/AuthContext";

const ANN = "release.gitops.io/";

export function Delivery() {
  const { data, error, refresh } = usePoll(api.rollouts, 2500);
  const { canOperate } = useAuth();
  const toast = useToast();
  const [detail] = data ?? [];

  async function startCandidate() {
    try {
      await api.startCandidate();
      toast({ tone: "success", title: "Candidate synced", detail: "Canary started at 10%" });
    } catch (e) {
      toast({ tone: "danger", title: "Could not start candidate", detail: (e as Error).message });
    }
    void refresh();
  }

  return (
    <>
      <PageHeader title="Progressive delivery"
        description="Canary stages 10 → 25 → 50 → 75 → 100%. Promotion requires every gate to pass; missing data pauses the rollout, a breach aborts it."
        actions={detail && <ActionBar detail={detail} onChanged={refresh} />} />

      {error && !data && <Callout tone="danger">{error.message}</Callout>}
      {!data && !error && <Card><Skeleton height={120} /></Card>}
      {data && !detail && <Card><Empty>No Rollout objects found in the watched namespaces.</Empty></Card>}

      {detail && (() => {
        const r = detail.rollout;
        const inFlight = r.candidateHash != null && r.candidateHash !== r.stableHash;
        return (
          <div className="ds-stack">
            {r.phase === "ABORTED" && (
              <Callout tone="danger">
                <strong>Candidate aborted automatically.</strong> {r.message} Stable traffic was restored without manual intervention.
              </Callout>
            )}
            {r.phase === "PAUSED" && <Callout tone="warning">{r.message}</Callout>}

            <Card title={<span className="ds-row">{r.namespace}/{r.name} <PhaseBadge phase={r.phase} /></span>}
              description={`Step ${Math.min(r.currentStep, r.totalSteps)} of ${r.totalSteps} · observed ${fmtRelative(r.observedAt)}`}
              actions={!inFlight && r.phase === "HEALTHY" && canOperate && (
                <Button size="sm" icon={<PlayCircle />} onClick={startCandidate} title="Lab only: simulate Argo CD syncing a new image">
                  Sync new candidate
                </Button>
              )}>
              <div className="ds-stack" style={{ gap: 28 }}>
                <RevisionPair rollout={r} />
                <StageTrack stages={r.stages} />
                <TrafficBar traffic={r.traffic} />
              </div>
            </Card>

            {detail.health && (
              <Card padded={false} title="Analysis gates"
                description={`Window ${detail.health.gates[0]?.reading?.window ?? "2m"} · failure limit 1 · inconclusive results pause, never promote`}
                actions={<Badge tone={gateMeta[detail.health.verdict].tone}>{gateMeta[detail.health.verdict].label}</Badge>}>
                <GateTable gates={detail.health.gates} />
                <details style={{ padding: "12px 20px", borderTop: "1px solid var(--border)" }}>
                  <summary className="muted" style={{ cursor: "pointer", fontSize: 13 }}>PromQL executed for this candidate</summary>
                  <div className="ds-stack" style={{ gap: 8, marginTop: 10 }}>
                    {detail.health.gates.map((g) => (
                      <div key={g.gate.id}>
                        <div className="subtle" style={{ fontSize: 12 }}>{g.gate.name}</div>
                        <code className="mono" style={{ fontSize: 11, wordBreak: "break-all", color: "var(--text-secondary)" }}>{g.reading?.query}</code>
                      </div>
                    ))}
                  </div>
                </details>
              </Card>
            )}

            <div className="ds-grid ds-grid-2">
              <Card padded={false} title="Controller events" description="Newest first">
                {r.events.length === 0 ? <Empty>No events recorded yet.</Empty> : (
                  <ol className="timeline">
                    {r.events.slice(0, 12).map((e, i) => (
                      <li key={i}>
                        <span className={`tl-dot ${e.type.toLowerCase()}`} aria-hidden />
                        <div><div style={{ fontWeight: 500 }}>{e.reason}</div><div className="muted">{e.message}</div></div>
                        <span className="subtle num" style={{ fontSize: 12 }}>{fmtTime(e.at)}</span>
                      </li>
                    ))}
                  </ol>
                )}
              </Card>
              <Card title="Release identity" description="Source revision → image → rollout revision">
                <KeyValue items={[
                  ["Version", <span className="mono" key="v">{r.annotations[`${ANN}version`] ?? "—"}</span>],
                  ["Commit", <span className="mono" key="c">{r.annotations[`${ANN}commit-sha`] ?? "—"}</span>],
                  ["Commit time", fmtTime(r.annotations[`${ANN}commit-time`])],
                  ["Candidate image", <span className="mono" key="i" style={{ wordBreak: "break-all" }}>{r.candidateImage ?? "—"}</span>],
                  ["Analysis run", <span className="mono" key="a">{r.analysis?.name ?? "—"}</span>],
                  ["Analysis phase", r.analysis ? <Badge key="p" tone={r.analysis.phase === "Failed" ? "danger" : "info"}>{r.analysis.phase}</Badge> : "—"],
                ]} />
              </Card>
            </div>
          </div>
        );
      })()}
    </>
  );
}
