import { AlertTriangle, DollarSign, Package, ShoppingBag } from "lucide-react";
import { BarChart, Callout, Card, Empty, PageHeader, Skeleton, Stat, fmtCurrency, fmtNumber, fmtRelative } from "@gitops/design-system";
import { api } from "../api/client";
import { usePoll } from "../api/usePoll";
import { OrderStatus } from "../components/OrderStatus";

export function Dashboard() {
  const { data, error } = usePoll(api.dashboard, 4000);
  return (
    <>
      <PageHeader title="Dashboard" description="Live business indicators from the CloudCart workload. Every order is a real transaction against inventory." />
      {error && !data && <Callout tone="danger">{error.message}</Callout>}
      <div className="ds-grid ds-grid-4">
        {!data ? [0, 1, 2, 3].map((i) => <div key={i} className="ds-card ds-stat"><Skeleton height={14} width={90} /><Skeleton height={30} width={110} /></div>) : (
          <>
            <Stat icon={<DollarSign size={14} />} label="Total revenue" value={fmtCurrency(data.totalRevenue)} foot="Completed orders only" />
            <Stat icon={<ShoppingBag size={14} />} label="Orders" value={fmtNumber(data.orderCount)}
              foot={`${fmtNumber(data.completedOrders)} completed · ${fmtNumber(data.failedOrders)} failed`} />
            <Stat icon={<Package size={14} />} label="Products" value={fmtNumber(data.productCount)} foot={`${data.customerCount} customers`} />
            <Stat icon={<AlertTriangle size={14} />} label="Low stock" value={fmtNumber(data.lowStockCount)}
              foot={data.lowStockCount ? "Below reorder threshold" : "All items above threshold"} />
          </>
        )}
      </div>

      <div className="ds-grid section-gap" style={{ gridTemplateColumns: "minmax(0,1.35fr) minmax(0,1fr)" }}>
        <Card title="Weekly revenue" description="Completed orders, last 7 days (UTC)">
          {data ? <BarChart label="Revenue per day" labels={data.weeklyRevenue.map((d) => d.day)} values={data.weeklyRevenue.map((d) => d.revenue)}
            format={(v) => (v >= 1000 ? `$${(v / 1000).toFixed(v >= 10000 ? 0 : 1)}k` : `$${v.toFixed(0)}`)} /> : <Skeleton height={200} />}
        </Card>
        <Card title="Recent orders" padded={false}>
          {!data ? <div style={{ padding: 20 }}><Skeleton height={160} /></div> : data.recentOrders.length === 0 ? <Empty>No orders yet. Place one from the Orders page.</Empty> : (
            <table className="ds-table">
              <tbody>
                {data.recentOrders.slice(0, 7).map((o) => (
                  <tr key={o.orderId}>
                    <td><div style={{ fontWeight: 500 }}>{o.customer}</div><div className="subtle" style={{ fontSize: 12 }}>#{o.orderId} · {fmtRelative(o.createdAt)}</div></td>
                    <td><OrderStatus status={o.status} /></td>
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
