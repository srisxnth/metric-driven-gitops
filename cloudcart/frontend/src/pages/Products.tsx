import { Badge, Card, PageHeader, Skeleton, fmtCurrency, fmtNumber } from "@gitops/design-system";
import { api } from "../api/client";
import { usePoll } from "../api/usePoll";

export function Products() {
  const { data } = usePoll(api.products, 10000);
  return (
    <>
      <PageHeader title="Products" description="Catalogue served by GET /api/v1/products." />
      <div className="ds-grid ds-grid-3">
        {!data ? [0, 1, 2].map((i) => <Card key={i}><Skeleton height={120} /></Card>) : data.map((p) => (
          <section key={p.id} className="ds-card product-card">
            <div className="product-art" aria-hidden><span>{p.name.split(" ").map((w) => w[0]).slice(0, 2).join("")}</span></div>
            <div style={{ padding: "16px 18px" }}>
              <div className="ds-row" style={{ justifyContent: "space-between" }}>
                <span className="subtle" style={{ fontSize: 12 }}>{p.category}</span>
                {p.lowStock ? <Badge tone="warning">Low stock</Badge> : <Badge tone="success">In stock</Badge>}
              </div>
              <h2 style={{ fontSize: 15, fontWeight: 600, marginTop: 6, letterSpacing: "-0.01em" }}>{p.name}</h2>
              <div className="ds-row" style={{ justifyContent: "space-between", marginTop: 10 }}>
                <span className="num" style={{ fontSize: 18, fontWeight: 600 }}>{fmtCurrency(p.price)}</span>
                <span className="subtle num" style={{ fontSize: 12 }}>{fmtNumber(p.stock)} units · <span className="mono">{p.sku}</span></span>
              </div>
            </div>
          </section>
        ))}
      </div>
    </>
  );
}
