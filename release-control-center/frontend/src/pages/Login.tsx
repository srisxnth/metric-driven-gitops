import { useState, type FormEvent } from "react";
import { Activity } from "lucide-react";
import { Button, Callout } from "@gitops/design-system";
import { useAuth } from "../auth/AuthContext";

export function Login() {
  const { signIn } = useAuth();
  const [user, setUser] = useState("operator");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await signIn(user, password);
    } catch {
      setError("Those credentials were not accepted.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="login-wrap">
      <div className="login-card">
        <div style={{ display: "flex", justifyContent: "center", marginBottom: 20 }}>
          <span className="ds-brand-mark" style={{ width: 40, height: 40, borderRadius: 11 }}><Activity size={20} strokeWidth={2.4} /></span>
        </div>
        <h1 style={{ textAlign: "center", fontSize: 22, fontWeight: 600, letterSpacing: "-0.02em" }}>Sign in to Release Control</h1>
        <p className="muted" style={{ textAlign: "center", marginTop: 6, marginBottom: 24, fontSize: 13 }}>
          Metric-driven GitOps delivery for CloudCart
        </p>
        <form className="ds-card" onSubmit={submit} style={{ padding: 20, display: "flex", flexDirection: "column", gap: 14 }}>
          {error && <Callout tone="danger">{error}</Callout>}
          <label className="ds-field">
            <span className="ds-label">Username</span>
            <select className="ds-select" value={user} onChange={(e) => setUser(e.target.value)}>
              <option value="operator">operator · can promote, pause, abort</option>
              <option value="viewer">viewer · read only</option>
            </select>
          </label>
          <label className="ds-field">
            <span className="ds-label">Password</span>
            <input className="ds-input" type="password" autoComplete="current-password" required autoFocus
              value={password} onChange={(e) => setPassword(e.target.value)} />
          </label>
          <Button type="submit" variant="primary" disabled={busy} style={{ height: 36 }}>
            {busy ? "Signing in…" : "Continue"}
          </Button>
        </form>
        <p className="login-hint">Credentials are issued from the cluster Secret <span className="mono">rcc-credentials</span>.</p>
      </div>
    </div>
  );
}
