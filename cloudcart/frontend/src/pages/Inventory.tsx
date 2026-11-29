import { Badge, Button, Card, Meter, PageHeader, Skeleton, fmtNumber, useToast } from "@gitops/design-system";
import { api } from "../api/client";
import { usePoll } from "../api/usePoll";

export function Inventory() {
  const { data, refresh } = usePoll(api.inventory, 5000);
  const toast = useToast();
  const max = Math.max(1, ...(data ?? []).map((p) => p.stock));

  async function restock(id: number, name: string) {
    await api.restock(id, 100);
    toast({ tone: "success", title: `Restocked ${name}`, detail: "+100 units" });
    void refresh();
  }

  return (
    <>
      <PageHeader title="Inventory" description="Stock levels, lowest first. Quantities change only inside committed order transactions." />
      <Card padded={false}>
        {!data ? <div style={{ padding: 20 }}><Skeleton height={200} /></div> : (
          <table className="ds-table">
            <thead><tr><th>Product</th><th>SKU</th><th style={{ width: "30%" }}>Level</th><th className="right">Units</th><th>Status</th><th /></tr></thead>
            <tbody>
              {data.map((p) => (
                <tr key={p.id}>
                  <td style={{ fontWeight: 500 }}>{p.name}</td>
                  <td className="mono subtle">{p.sku}</td>
                  <td><Meter value={(p.stock / max) * 100} label={`${p.name} stock`} color={p.lowStock ? "var(--warning)" : undefined} /></td>
                  <td className="right num">{fmtNumber(p.stock)}</td>
                  <td>{p.lowStock ? <Badge tone="warning">Reorder</Badge> : <Badge tone="success">Healthy</Badge>}</td>
                  <td className="right"><Button size="sm" variant="ghost" onClick={() => restock(p.id, p.name)}>Restock</Button></td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </Card>
    </>
  );
}
