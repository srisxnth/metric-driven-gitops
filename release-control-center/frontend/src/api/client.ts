import type { AuditEvent, DeploymentEvent, DoraReport, Me, Overview, RolloutAction, RolloutDetail, Settings, TrendPoint } from "./types";

const KEY = "rcc.credentials";

export class ApiError extends Error {
  constructor(public status: number, message: string) {
    super(message);
  }
}

/** Credentials live only in sessionStorage for the tab's lifetime; the API is stateless HTTP Basic over TLS. */
export const credentials = {
  get: (): string | null => {
    try { return sessionStorage.getItem(KEY); } catch { return null; }
  },
  set: (user: string, password: string) => {
    try { sessionStorage.setItem(KEY, btoa(`${user}:${password}`)); } catch { /* storage unavailable */ }
  },
  clear: () => {
    try { sessionStorage.removeItem(KEY); } catch { /* storage unavailable */ }
  },
};

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const auth = credentials.get();
  const res = await fetch(path, {
    ...init,
    headers: { Accept: "application/json", ...(init.body ? { "Content-Type": "application/json" } : {}), ...(auth ? { Authorization: `Basic ${auth}` } : {}), ...init.headers },
  });
  if (!res.ok) {
    let detail = res.statusText;
    try { detail = ((await res.json()) as { detail?: string }).detail ?? detail; } catch { /* not json */ }
    if (res.status === 401) window.dispatchEvent(new Event("rcc:unauthorized"));
    throw new ApiError(res.status, detail);
  }
  return (await res.json()) as T;
}

export const api = {
  me: () => request<Me>("/api/v1/me"),
  overview: () => request<Overview>("/api/v1/overview"),
  rollouts: () => request<RolloutDetail[]>("/api/v1/rollouts"),
  rollout: (ns: string, name: string) => request<RolloutDetail>(`/api/v1/rollouts/${ns}/${name}`),
  act: (ns: string, name: string, action: RolloutAction) =>
    request<RolloutDetail>(`/api/v1/rollouts/${ns}/${name}/${action.toLowerCase()}`, { method: "POST" }),
  dora: (days: number) => request<DoraReport>(`/api/v1/dora?days=${days}`),
  trend: (weeks: number) => request<TrendPoint[]>(`/api/v1/dora/trend?weeks=${weeks}`),
  deployments: () => request<DeploymentEvent[]>("/api/v1/dora/deployments"),
  settings: () => request<Settings>("/api/v1/settings"),
  audit: () => request<AuditEvent[]>("/api/v1/audit"),
  startCandidate: (tag?: string) => request<unknown>("/api/v1/simulation/candidates", { method: "POST", body: JSON.stringify({ tag }) }),
};
