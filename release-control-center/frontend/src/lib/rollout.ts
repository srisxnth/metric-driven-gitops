import type { Tone } from "@gitops/design-system";
import type { GateResult, GateStatus, RolloutAction, RolloutPhase, StageStatus } from "../api/types";

export const phaseMeta: Record<RolloutPhase, { label: string; tone: Tone; live?: boolean }> = {
  HEALTHY: { label: "Healthy", tone: "success" },
  PROGRESSING: { label: "Progressing", tone: "info", live: true },
  PAUSED: { label: "Paused", tone: "warning" },
  DEGRADED: { label: "Degraded", tone: "danger" },
  ABORTED: { label: "Aborted", tone: "danger" },
  UNKNOWN: { label: "Unknown", tone: "neutral" },
};

export const gateMeta: Record<GateStatus, { label: string; tone: Tone }> = {
  PASS: { label: "Passing", tone: "success" },
  FAIL: { label: "Breached", tone: "danger" },
  INCONCLUSIVE: { label: "Inconclusive", tone: "warning" },
};

export const stageTone: Record<StageStatus, string> = {
  PASSED: "var(--success)",
  ACTIVE: "var(--accent)",
  PENDING: "var(--border-strong)",
  FAILED: "var(--danger)",
};

export const actionMeta: Record<RolloutAction, { label: string; confirm?: string; variant: "default" | "primary" | "danger" }> = {
  PROMOTE: { label: "Promote", variant: "primary", confirm: "Skip the remaining pause and advance the canary to its next stage. The analysis gates continue to run." },
  PAUSE: { label: "Pause", variant: "default" },
  RESUME: { label: "Resume", variant: "default" },
  ABORT: { label: "Abort", variant: "danger", confirm: "Route 100% of traffic back to the stable revision and scale the candidate down. A retry re-runs the full analysis." },
  RETRY: { label: "Retry", variant: "default", confirm: "Restart the canary from the first stage. Every gate is evaluated again from scratch." },
};

/** "≥ 98%" / "≤ 500 ms" */
export function thresholdLabel(g: GateResult["gate"]): string {
  const sym = g.comparison === "AT_LEAST" ? "≥" : "≤";
  return `${sym} ${g.threshold}${g.unit === "%" ? "%" : " ms"}`;
}

export function valueLabel(r: GateResult): string {
  const v = r.reading?.value;
  if (v == null || !Number.isFinite(v)) return "No data";
  return r.gate.unit === "%" ? `${v.toFixed(1)}%` : `${v.toFixed(1)} ms`;
}

export function marginLabel(r: GateResult): string {
  if (r.margin == null) return "—";
  const sign = r.margin >= 0 ? "+" : "−";
  const abs = Math.abs(r.margin);
  return r.gate.unit === "%" ? `${sign}${abs.toFixed(1)} pp` : `${sign}${abs.toFixed(0)} ms`;
}

/**
 * Position of the measured value on a 0..1 scale, for the inline gate gauge.
 * Percentage gates are drawn on 90..100% (where the thresholds live); latency on 0..2x threshold.
 */
export function gaugePosition(r: GateResult): { value: number | null; threshold: number } {
  const g = r.gate;
  const v = r.reading?.value;
  if (g.unit === "%") {
    const lo = 90;
    const scale = (x: number) => Math.max(0, Math.min(1, (x - lo) / (100 - lo)));
    return { value: v == null || !Number.isFinite(v) ? null : scale(v), threshold: scale(g.threshold) };
  }
  const hi = g.threshold * 2;
  const scale = (x: number) => Math.max(0, Math.min(1, x / hi));
  return { value: v == null || !Number.isFinite(v) ? null : scale(v), threshold: scale(g.threshold) };
}
