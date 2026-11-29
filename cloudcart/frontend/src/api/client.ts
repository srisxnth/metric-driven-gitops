import type { Customer, Dashboard, FaultMode, FaultModeInfo, FaultState, Order, Product, ReleaseInfo } from "./types";

export class ApiError extends Error {
  constructor(public status: number, message: string, public body?: unknown) {
    super(message);
  }
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const res = await fetch(path, {
    ...init,
    headers: { Accept: "application/json", ...(init.body ? { "Content-Type": "application/json" } : {}), ...init.headers },
  });
  const text = await res.text();
  const body: unknown = text ? JSON.parse(text) : null;
  if (!res.ok && res.status !== 422) {
    throw new ApiError(res.status, (body as { detail?: string } | null)?.detail ?? res.statusText, body);
  }
  return body as T;
}

const operatorHeaders = (token: string) => ({ "X-Operator-Token": token, "X-Operator-Id": "cloudcart-ui" });

export const api = {
  dashboard: () => request<Dashboard>("/api/v1/dashboard"),
  products: () => request<Product[]>("/api/v1/products"),
  inventory: () => request<Product[]>("/api/v1/inventory"),
  restock: (id: number, quantity: number) =>
    request<Product>(`/api/v1/inventory/${id}/restock`, { method: "POST", body: JSON.stringify({ quantity }) }),
  customers: () => request<Customer[]>("/api/v1/customers"),
  orders: () => request<Order[]>("/api/v1/orders?limit=50"),
  /** Returns the order for both 201 (COMPLETED) and 422 (FAILED) so the UI always shows an explicit outcome. */
  placeOrder: (customerId: number, lines: { productId: number; quantity: number }[]) =>
    request<Order>("/api/v1/orders", { method: "POST", body: JSON.stringify({ customerId, lines }) }),
  release: () => request<ReleaseInfo>("/api/v1/release"),
  faultState: () => request<FaultState>("/api/v1/faults"),
  faultModes: () => request<FaultModeInfo[]>("/api/v1/faults/modes"),
  activateFault: (mode: FaultMode, durationSeconds: number, token: string) =>
    request<FaultState>("/api/v1/faults", { method: "PUT", headers: operatorHeaders(token), body: JSON.stringify({ mode, durationSeconds }) }),
  resetFault: (token: string) => request<FaultState>("/api/v1/faults/reset", { method: "POST", headers: operatorHeaders(token) }),
};
