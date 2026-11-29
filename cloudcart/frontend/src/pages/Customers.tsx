import { Card, PageHeader, Skeleton } from "@gitops/design-system";
import { api } from "../api/client";
import { usePoll } from "../api/usePoll";

export function Customers() {
  const { data } = usePoll(api.customers, 30000);
  return (
    <>
      <PageHeader title="Customers" description="Synthetic demonstration records only. No real personal or payment data is stored." />
      <Card padded={false}>
        {!data ? <div style={{ padding: 20 }}><Skeleton height={160} /></div> : (
          <table className="ds-table">
            <thead><tr><th>Name</th><th>Email</th><th>City</th></tr></thead>
            <tbody>
              {data.map((c) => (
                <tr key={c.id}>
                  <td>
                    <div className="ds-row">
                      <span className="avatar" aria-hidden>{c.name.split(" ").map((w) => w[0]).join("")}</span>
                      <span style={{ fontWeight: 500 }}>{c.name}</span>
                    </div>
                  </td>
                  <td className="mono muted">{c.email}</td>
                  <td>{c.city}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </Card>
    </>
  );
}
