import { Check, Circle, X } from "lucide-react";
import { Badge, fmtNumber } from "@gitops/design-system";
import type { GateResult, Rollout, RolloutPhase, StageView, TrafficSplit } from "../api/types";
import { gateMeta, gaugePosition, marginLabel, phaseMeta, stageTone, thresholdLabel, valueLabel } from "../lib/rollout";

export function PhaseBadge({ phase }: { phase: RolloutPhase }) {
  const m = phaseMeta[phase];
  return <Badge tone={m.tone} live={m.live}>{m.label}</Badge>;
}

/** Five-stage canary track (10/25/50/75/100). Status is conveyed by icon and text, not colour alone (§8.5). */
export function StageTrack({ stages }: { stages: StageView[] }) {
  return (
    <ol className="stage-track" aria-label="Canary stages">
      {stages.map((s, i) => (
        <li key={s.index} className={`stage ${s.status.toLowerCase()}`}>
          <div className="stage-node" style={{ borderColor: stageTone[s.status], color: stageTone[s.status] }}>
            {s.status === "PASSED" ? <Check size={13} strokeWidth={3} /> : s.status === "FAILED" ? <X size={13} strokeWidth={3} />
              : s.status === "ACTIVE" ? <span className="stage-pulse" /> : <Circle size={6} fill="currentColor" />}
          </div>
          {i < stages.length - 1 && <div className="stage-line" style={{ background: s.status === "PASSED" ? "var(--success)" : "var(--border)" }} />}
          <div className="stage-weight num">{s.weight}%</div>
          <div className="stage-status">{s.status === "PASSED" ? "Passed" : s.status === "ACTIVE" ? "Active" : s.status === "FAILED" ? "Failed" : "Pending"}</div>
        </li>
      ))}
    </ol>
  );
}

/** Stable/candidate split from the controller's single authoritative weight (fixes report §7.8). */
export function TrafficBar({ traffic }: { traffic: TrafficSplit }) {
  return (
    <div>
      <div className="traffic-bar" role="img" aria-label={`Stable ${traffic.stablePercent}%, candidate ${traffic.canaryPercent}%`}>
        <span className="traffic-stable" style={{ width: `${traffic.stablePercent}%` }} />
        <span className="traffic-canary" style={{ width: `${traffic.canaryPercent}%` }} />
      </div>
      <div className="ds-row" style={{ justifyContent: "space-between", marginTop: 8, fontSize: 12 }}>
        <span><i className="legend-dot" style={{ background: "var(--text)" }} />Stable <strong className="num">{traffic.stablePercent}%</strong></span>
        <span className="subtle mono" title="Source of the weight">{traffic.source}</span>
        <span>Candidate <strong className="num">{traffic.canaryPercent}%</strong><i className="legend-dot" style={{ background: "var(--accent)", marginLeft: 6, marginRight: 0 }} /></span>
      </div>
    </div>
  );
}

function Gauge({ r }: { r: GateResult }) {
  const { value, threshold } = gaugePosition(r);
  const higherIsBetter = r.gate.comparison === "AT_LEAST";
  return (
    <div className="gauge" aria-hidden>
      <div className="gauge-ok" style={higherIsBetter ? { left: `${threshold * 100}%`, right: 0 } : { left: 0, width: `${threshold * 100}%` }} />
      <div className="gauge-threshold" style={{ left: `${threshold * 100}%` }} />
      {value != null && <div className={`gauge-value ${r.status.toLowerCase()}`} style={{ left: `${value * 100}%` }} />}
    </div>
  );
}

export function GateTable({ gates }: { gates: GateResult[] }) {
  return (
    <table className="ds-table">
      <thead>
        <tr>
          <th>Gate</th>
          <th>Threshold</th>
          <th className="right">Candidate</th>
          <th style={{ width: "22%" }}>Position</th>
          <th className="right">Margin</th>
          <th className="right">Samples</th>
          <th>Status</th>
        </tr>
      </thead>
      <tbody>
        {gates.map((g) => (
          <tr key={g.gate.id} title={g.reason}>
            <td>
              <div style={{ fontWeight: 500 }}>{g.gate.name}</div>
              <div className="subtle mono" style={{ fontSize: 11 }}>{g.gate.requirement}</div>
            </td>
            <td className="mono">{thresholdLabel(g.gate)}</td>
            <td className="right num" style={{ fontWeight: 600 }}>{valueLabel(g)}</td>
            <td><Gauge r={g} /></td>
            <td className={`right num ${g.margin != null && g.margin < 0 ? "text-danger" : "muted"}`}>{marginLabel(g)}</td>
            <td className="right num muted">{fmtNumber(g.reading?.sampleCount ?? null)}</td>
            <td><Badge tone={gateMeta[g.status].tone}>{gateMeta[g.status].label}</Badge></td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}

export function RevisionPair({ rollout }: { rollout: Rollout }) {
  const inFlight = rollout.candidateHash && rollout.candidateHash !== rollout.stableHash;
  return (
    <div className="revision-pair">
      <div className="revision">
        <div className="revision-label">Stable</div>
        <div className="revision-image mono">{rollout.stableImage?.split("/").pop() ?? "—"}</div>
        <div className="subtle mono" style={{ fontSize: 11 }}>hash {rollout.stableHash ?? "—"}</div>
      </div>
      <div className="revision-arrow" aria-hidden>→</div>
      <div className={`revision ${inFlight ? "candidate" : ""}`}>
        <div className="revision-label">Candidate</div>
        <div className="revision-image mono">{inFlight ? rollout.candidateImage?.split("/").pop() : "None in flight"}</div>
        <div className="subtle mono" style={{ fontSize: 11 }}>{inFlight ? `hash ${rollout.candidateHash}` : "awaiting next sync"}</div>
      </div>
    </div>
  );
}
