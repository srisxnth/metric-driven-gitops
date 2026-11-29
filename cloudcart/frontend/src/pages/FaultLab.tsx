import { useEffect, useState } from "react";
import { Cpu, Gauge, MemoryStick, RotateCcw, ServerCrash, ShieldCheck, Timer } from "lucide-react";
import { Badge, Button, Callout, Card, KeyValue, PageHeader, Segmented, fmtTime, useToast } from "@gitops/design-system";
import { api } from "../api/client";
import type { FaultMode, FaultModeInfo } from "../api/types";
import { usePoll } from "../api/usePoll";

const ICON: Record<FaultMode, JSX.Element> = {
  NORMAL: <ShieldCheck />, HIGH_LATENCY: <Timer />, HTTP_ERRORS: <ServerCrash />,
  TRANSACTION_FAILURE: <Gauge />, CPU_STRESS: <Cpu />, MEMORY_STRESS: <MemoryStick />,
};
const TITLE: Record<FaultMode, string> = {
  NORMAL: "Normal", HIGH_LATENCY: "High latency", HTTP_ERRORS: "HTTP 500 errors",
  TRANSACTION_FAILURE: "Transaction failures", CPU_STRESS: "CPU pressure", MEMORY_STRESS: "Memory pressure",
};
const TOKEN_KEY = "cloudcart.operatorToken";

/** Controlled, bounded, audited fault injection (report §5.3, Table 6.2). Writes need the operator token. */
export function FaultLab() {
  const { data: state, refresh } = usePoll(api.faultState, 2000);
  const [modes, setModes] = useState<FaultModeInfo[]>([]);
  const [duration, setDuration] = useState<"120" | "300" | "600">("300");
  const [token, setToken] = useState(() => { try { return sessionStorage.getItem(TOKEN_KEY) ?? ""; } catch { return ""; } });
  const [busy, setBusy] = useState(false);
  const toast = useToast();

  useEffect(() => { void api.faultModes().then(setModes); }, []);
  useEffect(() => { try { sessionStorage.setItem(TOKEN_KEY, token); } catch { /* storage unavailable */ } }, [token]);

  async function activate(mode: FaultMode) {
    setBusy(true);
    try {
      if (mode === "NORMAL") await api.resetFault(token);
      else await api.activateFault(mode, Number(duration), token);
      toast({ tone: "success", title: mode === "NORMAL" ? "Fault cleared" : `${TITLE[mode]} armed`, detail: mode === "NORMAL" ? "Instance back to NORMAL" : `Auto-resets in ${Number(duration) / 60} min` });
    } catch (e) {
      toast({ tone: "danger", title: "Request rejected", detail: (e as Error).message });
    } finally {
      setBusy(false);
      void refresh();
    }
  }

  const active = state?.mode ?? "NORMAL";
  const writable = !!state?.labEnabled && !!state?.injectionPermitted;

  return (
    <>
      <PageHeader title="Fault injection lab"
        description="Change candidate behaviour during a controlled release experiment. Faults are bounded in time, scoped to canary pods and reset automatically."
        actions={<Button icon={<RotateCcw />} disabled={busy || active === "NORMAL" || !token} onClick={() => activate("NORMAL")}>Reset to normal</Button>} />

      {state && !state.labEnabled && (
        <Callout tone="info">The lab is disabled on this instance (<span className="mono">FAULT_LAB_ENABLED=false</span>). This is the default for stable pods and production.</Callout>
      )}
      {state && state.labEnabled && !state.injectionPermitted && (
        <Callout tone="warning">This pod is labelled <span className="mono">role={state.podRole}</span>. Injection is scoped to canary pods ({state.scope}).</Callout>
      )}

      <div className="ds-grid section-gap" style={{ gridTemplateColumns: "minmax(0,1.6fr) minmax(0,1fr)" }}>
        <div className="ds-grid ds-grid-2" style={{ alignContent: "start" }}>
          {modes.map((m) => {
            const on = m.mode === active;
            return (
              <button key={m.mode} type="button" className={`fault-card${on ? " on" : ""}${m.mode === "NORMAL" ? " normal" : ""}`}
                disabled={busy || !token || (!writable && m.mode !== "NORMAL")} onClick={() => activate(m.mode)} aria-pressed={on}>
                <div className="ds-row" style={{ justifyContent: "space-between" }}>
                  <span className="fault-icon">{ICON[m.mode]}</span>
                  {on ? <Badge tone={m.mode === "NORMAL" ? "success" : "danger"} live={m.mode !== "NORMAL"}>Active</Badge> : <span className="subtle" style={{ fontSize: 12 }}>Select</span>}
                </div>
                <div className="fault-title">{TITLE[m.mode]}</div>
                <div className="muted" style={{ fontSize: 13 }}>{m.behaviour}</div>
                <div className="fault-expect"><span className="subtle">Expected</span> {m.expectedMeasurement}</div>
              </button>
            );
          })}
        </div>

        <div className="ds-stack">
          <Card title="Operator authorisation" description="Required for every write (X-Operator-Token)">
            <div className="ds-stack" style={{ gap: 12 }}>
              <input className="ds-input" type="password" placeholder="Paste operator token" value={token}
                onChange={(e) => setToken(e.target.value)} aria-label="Operator token" autoComplete="off" />
              <div className="ds-field">
                <span className="ds-label">Duration</span>
                <Segmented label="Fault duration" value={duration} onChange={setDuration}
                  options={[{ value: "120", label: "2 min" }, { value: "300", label: "5 min" }, { value: "600", label: "10 min" }]} />
              </div>
            </div>
          </Card>
          <Card title="Instance state">
            <KeyValue items={[
              ["Mode", <Badge key="m" tone={active === "NORMAL" ? "success" : "danger"}>{TITLE[active]}</Badge>],
              ["Pod role", <span key="r" className="mono">{state?.podRole ?? "—"}</span>],
              ["Scope", <span key="s" className="mono">{state?.scope ?? "—"}</span>],
              ["Activated", fmtTime(state?.activatedAt)],
              ["Auto-reset at", fmtTime(state?.expiresAt)],
              ["By", <span key="b" className="mono">{state?.activatedBy ?? "—"}</span>],
            ]} />
          </Card>
        </div>
      </div>
    </>
  );
}
