import { Badge, Card, Empty, PageHeader, Skeleton, fmtTime } from "@gitops/design-system";
import { api } from "../api/client";
import { usePoll } from "../api/usePoll";

export function Audit() {
  const { data } = usePoll(api.audit, 5000);
  return (
    <>
      <PageHeader title="Audit log" description="Actor, time, action and revision for every privileged request, including rejected ones." />
      <Card padded={false}>
        {!data ? <div style={{ padding: 20 }}><Skeleton height={120} /></div> : data.length === 0 ? <Empty>No operator actions yet.</Empty> : (
          <table className="ds-table">
            <thead><tr><th>Time</th><th>Actor</th><th>Action</th><th>Target</th><th>Revision</th><th>Outcome</th><th>Detail</th></tr></thead>
            <tbody>
              {data.map((e) => (
                <tr key={e.id}>
                  <td className="num subtle" style={{ whiteSpace: "nowrap" }}>{fmtTime(e.at)}</td>
                  <td style={{ fontWeight: 500 }}>{e.actor}</td>
                  <td className="mono">{e.action}</td>
                  <td className="mono">{e.target}</td>
                  <td className="mono">{e.revision ?? "—"}</td>
                  <td><Badge tone={e.outcome === "REJECTED" ? "danger" : "success"}>{e.outcome.toLowerCase()}</Badge></td>
                  <td className="muted" style={{ maxWidth: 360 }}>{e.detail}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </Card>
    </>
  );
}
