import { useState } from "react";
import { FastForward, Pause, Play, RotateCcw, Square } from "lucide-react";
import { Button, ConfirmDialog, useToast } from "@gitops/design-system";
import { api } from "../api/client";
import type { RolloutAction, RolloutDetail } from "../api/types";
import { actionMeta } from "../lib/rollout";
import { useAuth } from "../auth/AuthContext";

const ICONS: Record<RolloutAction, JSX.Element> = {
  PROMOTE: <FastForward />, PAUSE: <Pause />, RESUME: <Play />, ABORT: <Square />, RETRY: <RotateCcw />,
};
const ORDER: RolloutAction[] = ["PAUSE", "RESUME", "PROMOTE", "RETRY", "ABORT"];

/**
 * Operator controls. Buttons are enabled from the server's allowedActions (state machine), every action is
 * a request to the controller, and the view re-reads controller state afterwards (report §4.4).
 */
export function ActionBar({ detail, onChanged }: { detail: RolloutDetail; onChanged: () => void }) {
  const { canOperate } = useAuth();
  const toast = useToast();
  const [pending, setPending] = useState<RolloutAction | null>(null);
  const [busy, setBusy] = useState(false);
  const { namespace, name } = detail.rollout;

  async function run(a: RolloutAction) {
    setPending(null);
    setBusy(true);
    try {
      await api.act(namespace, name, a);
      toast({ tone: "success", title: `${actionMeta[a].label} requested`, detail: `${namespace}/${name} · controller state refreshed` });
    } catch (e) {
      toast({ tone: "danger", title: `${actionMeta[a].label} rejected`, detail: (e as Error).message });
    } finally {
      setBusy(false);
      onChanged();
    }
  }

  return (
    <>
      <div className="ds-row" style={{ flexWrap: "wrap" }}>
        {ORDER.map((a) => {
          const allowed = detail.allowedActions.includes(a);
          if (!allowed && (a === "RESUME" || a === "RETRY")) return null;
          return (
            <Button key={a} size="sm" variant={actionMeta[a].variant} icon={ICONS[a]}
              disabled={!canOperate || !allowed || busy}
              title={!canOperate ? "Operator role required" : !allowed ? `Not permitted while ${detail.rollout.phase.toLowerCase()}` : undefined}
              onClick={() => (actionMeta[a].confirm ? setPending(a) : run(a))}>
              {actionMeta[a].label}
            </Button>
          );
        })}
      </div>
      <ConfirmDialog
        open={pending !== null}
        title={pending ? `${actionMeta[pending].label} ${name}?` : ""}
        body={pending ? actionMeta[pending].confirm : ""}
        confirmLabel={pending ? actionMeta[pending].label : ""}
        tone={pending === "ABORT" ? "danger" : "accent"}
        onConfirm={() => pending && run(pending)}
        onCancel={() => setPending(null)}
      />
    </>
  );
}
