import { useEffect, useMemo, useState, type FormEvent } from "react";
import { Minus, Plus } from "lucide-react";
import { Button, Callout, Card, Empty, PageHeader, Skeleton, fmtCurrency, fmtTime, useToast } from "@gitops/design-system";
import { api, ApiError } from "../api/client";
import type { Customer, Order, Product } from "../api/types";
import { usePoll } from "../api/usePoll";
import { cartTotal, clampQuantity, toOrderLines } from "../lib/cart";
import { OrderStatus } from "../components/OrderStatus";

export function Orders() {
  const orders = usePoll(api.orders, 4000);
  const [products, setProducts] = useState<Product[]>([]);
  const [customers, setCustomers] = useState<Customer[]>([]);
  const [customerId, setCustomerId] = useState<number | null>(null);
  const [qty, setQty] = useState<Record<number, number>>({});
  const [last, setLast] = useState<Order | null>(null);
  const [busy, setBusy] = useState(false);
  const toast = useToast();

  useEffect(() => {
    void api.products().then(setProducts);
    void api.customers().then((c) => { setCustomers(c); setCustomerId(c[0]?.id ?? null); });
  }, []);

  const total = useMemo(() => cartTotal(products, qty), [products, qty]);
  const lines = toOrderLines(qty);

  async function submit(e: FormEvent) {
    e.preventDefault();
    if (!customerId || lines.length === 0) return;
    setBusy(true);
    try {
      const o = await api.placeOrder(customerId, lines);
      setLast(o);
      if (o.status === "COMPLETED") { setQty({}); toast({ tone: "success", title: `Order #${o.orderId} completed`, detail: fmtCurrency(o.total) }); }
      else toast({ tone: "danger", title: `Order #${o.orderId} failed`, detail: o.failureReason ?? undefined });
    } catch (err) {
      toast({ tone: "danger", title: "Order rejected", detail: err instanceof ApiError ? err.message : String(err) });
    } finally {
      setBusy(false);
      void orders.refresh();
    }
  }

  const step = (id: number, d: number) => setQty((q) => ({ ...q, [id]: clampQuantity((q[id] ?? 0) + d) }));

  return (
    <>
      <PageHeader title="Orders" description="Orders reserve inventory and commit atomically. A failed transaction is recorded explicitly and leaves stock untouched." />
      <div className="ds-grid" style={{ gridTemplateColumns: "minmax(0,1fr) minmax(0,1.5fr)" }}>
        <form className="ds-card" onSubmit={submit}>
          <div className="ds-card-header"><div><h2 className="ds-card-title">New order</h2><p className="ds-card-desc">POST /api/v1/orders</p></div></div>
          <div className="ds-card-body ds-stack">
            <label className="ds-field">
              <span className="ds-label">Customer</span>
              <select className="ds-select" value={customerId ?? ""} onChange={(e) => setCustomerId(Number(e.target.value))}>
                {customers.map((c) => <option key={c.id} value={c.id}>{c.name} · {c.city}</option>)}
              </select>
            </label>
            <div className="ds-stack" style={{ gap: 8 }}>
              {products.map((p) => (
                <div key={p.id} className="ds-row line-item">
                  <div style={{ minWidth: 0 }}>
                    <div style={{ fontWeight: 500, fontSize: 13 }}>{p.name}</div>
                    <div className="subtle num" style={{ fontSize: 12 }}>{fmtCurrency(p.price)}</div>
                  </div>
                  <div className="ds-spacer" />
                  <div className="stepper">
                    <button type="button" aria-label={`Fewer ${p.name}`} onClick={() => step(p.id, -1)}><Minus size={13} /></button>
                    <span className="num">{qty[p.id] ?? 0}</span>
                    <button type="button" aria-label={`More ${p.name}`} onClick={() => step(p.id, 1)}><Plus size={13} /></button>
                  </div>
                </div>
              ))}
            </div>
            {last && (
              <Callout tone={last.status === "COMPLETED" ? "success" : "danger"}>
                Order #{last.orderId} {last.status === "COMPLETED" ? "completed" : "failed"} · served by <span className="mono">{last.servedByVersion}</span>
                {last.failureReason && <div style={{ marginTop: 4 }}>{last.failureReason}</div>}
              </Callout>
            )}
          </div>
          <div className="ds-card-footer ds-row" style={{ justifyContent: "space-between" }}>
            <span className="num" style={{ fontWeight: 600 }}>Total {fmtCurrency(total)}</span>
            <Button type="submit" variant="primary" disabled={busy || lines.length === 0}>{busy ? "Placing…" : "Place order"}</Button>
          </div>
        </form>

        <Card title="Order history" padded={false} description="Latest 50 orders">
          {!orders.data ? <div style={{ padding: 20 }}><Skeleton height={200} /></div> : orders.data.length === 0 ? <Empty>No orders yet.</Empty> : (
            <table className="ds-table">
              <thead><tr><th>Order</th><th>Customer</th><th>Status</th><th>Version</th><th className="right">Total</th></tr></thead>
              <tbody>
                {orders.data.map((o) => (
                  <tr key={o.orderId} title={o.failureReason ?? undefined}>
                    <td><div className="mono" style={{ fontWeight: 500 }}>#{o.orderId}</div><div className="subtle" style={{ fontSize: 12 }}>{fmtTime(o.createdAt)}</div></td>
                    <td>{o.customer}</td>
                    <td><OrderStatus status={o.status} /></td>
                    <td className="mono subtle">{o.servedByVersion}</td>
                    <td className="right num" style={{ fontWeight: 600 }}>{fmtCurrency(o.total)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </Card>
      </div>
    </>
  );
}
