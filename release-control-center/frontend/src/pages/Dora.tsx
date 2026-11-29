import { useState } from "react";
import { Info } from "lucide-react";
import { Badge, Card, LineChart, BarChart, PageHeader, Segmented, Skeleton, Stat, fmtDuration, fmtNumber, fmtPercent, fmtTime, shortSha } from "@gitops/design-system";
import { api } from "../api/client";
import { usePoll } from "../api/usePoll";
import type { DoraReport } from "../api/types";

const BAND_TONE: Record<string, "success" | "info" | "warning" | "danger" | "neutral"> = {
  Elite: "success", High: "info", Medium: "warning", Low: "danger", "n/a": "neutral",
};

export function Dora() {
  const [days, setDays] = useState<"7" | "30" | "90">("7");
  const report = usePoll(() => api.dora(Number(days)), 10000);
  const trend = usePoll(() => api.trend(8), 30000);
  const deployments = usePoll(api.deployments, 10000);
  const r: DoraReport | null = report.data;
  const weeks = trend.data ?? [];
  const labels = weeks.map((w) => new Date(w.weekStart).toLocaleDateString("en-GB", { day: "2-digit", month: "short" }));

  return (
    <>
      <PageHeader title="DORA metrics"
        description="Computed from distinct, controller-confirmed deployment events. Each value shows its denominator so it can be reconciled with the event log."
        actions={<Segmented label="Reporting window" value={days} onChange={setDays}
          options={[{ value: "7", label: "7 days" }, { value: "30", label: "30 days" }, { value: "90", label: "90 days" }]} />} />

      {!r ? <div className="ds-grid ds-grid-4">{[0, 1, 2, 3].map((i) => <div key={i} className="ds-card ds-stat"><Skeleton height={60} /></div>)}</div> : (
        <div className="ds-grid ds-grid-4">
          <Stat label={<>Deployment frequency <Band v={r.classification.deploymentFrequency} /></>}
            value={fmtNumber(r.deploymentFrequencyPerDay, 1)} unit="/ day"
            foot={`${r.successfulDeployments} successful over ${fmtNumber(r.windowDays, 0)} days`} />
          <Stat label={<>Change lead time <Band v={r.classification.leadTime} /></>}
            value={fmtNumber(r.leadTimeMedianHours, 1)} unit="h"
            foot={`Median commit → deploy · mean ${fmtNumber(r.leadTimeMeanHours, 1)} h`} />
          <Stat label={<>Change failure rate <Band v={r.classification.changeFailureRate} /></>}
            value={fmtPercent(r.changeFailureRatePercent)}
            foot={`${r.failedDeployments} failed of ${r.deployments} distinct deployments`} />
          <Stat label={<>Time to recovery <Band v={r.classification.timeToRecovery} /></>}
            value={fmtDuration(r.meanTimeToRecoveryMinutes)}
            foot={`Mean of ${r.recoveries} recoveries · abort → stable restored`} />
        </div>
      )}

      <div className="ds-grid ds-grid-2 section-gap">
        <Card title="Throughput" description="Deployments per day, weekly">
          {weeks.length ? <BarChart label="Deployment frequency per week" labels={labels}
            values={weeks.map((w) => w.report.deploymentFrequencyPerDay ?? 0)} format={(v) => v.toFixed(1)} /> : <Skeleton height={200} />}
        </Card>
        <Card title="Stability" description="Change failure rate (%), weekly">
          {weeks.length ? <LineChart label="Change failure rate per week" labels={labels}
            series={[{ key: "cfr", label: "CFR", color: "var(--chart-4)", values: weeks.map((w) => w.report.changeFailureRatePercent) }]}
            format={(v) => `${v.toFixed(0)}%`} /> : <Skeleton height={200} />}
        </Card>
        <Card title="Lead time" description="Median commit → deploy (hours), weekly">
          {weeks.length ? <LineChart label="Lead time per week" labels={labels}
            series={[{ key: "lt", label: "Lead time", color: "var(--chart-1)", values: weeks.map((w) => w.report.leadTimeMedianHours) }]}
            format={(v) => `${v.toFixed(1)}h`} /> : <Skeleton height={200} />}
        </Card>
        <Card title="Recovery" description="Mean time to restore stable service (minutes), weekly">
          {weeks.length ? <LineChart label="Time to recovery per week" labels={labels}
            series={[{ key: "mttr", label: "MTTR", color: "var(--chart-2)", values: weeks.map((w) => w.report.meanTimeToRecoveryMinutes) }]}
            format={(v) => `${v.toFixed(0)}m`} /> : <Skeleton height={200} />}
        </Card>
      </div>

      <Card className="section-gap" padded={false} title="Deployment events" description="The rows behind the cards above (latest 20)">
        <table className="ds-table">
          <thead><tr><th>Deployment</th><th>Version</th><th>Commit</th><th>Status</th><th>Source</th><th className="right">Finished</th></tr></thead>
          <tbody>
            {(deployments.data ?? []).map((d) => (
              <tr key={d.deploymentId}>
                <td className="mono" style={{ fontSize: 12 }}>{d.deploymentId}</td>
                <td className="mono">{d.version ?? "—"}</td>
                <td className="mono">{shortSha(d.commitSha)}</td>
                <td><Badge tone={d.status === "SUCCEEDED" ? "success" : "danger"}>{d.status === "SUCCEEDED" ? "Succeeded" : "Failed"}</Badge></td>
                <td><Badge dot={false}>{d.source}</Badge></td>
                <td className="right subtle num">{fmtTime(d.finishedAt)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </Card>

      {r && (
        <Card className="section-gap" title={<span className="ds-row"><Info size={15} /> Definitions used</span>}
          description={r.classification.note}>
          <ul className="definitions">{r.definitions.map((d) => <li key={d}>{d}</li>)}</ul>
        </Card>
      )}
    </>
  );
}

function Band({ v }: { v: string }) {
  return <Badge tone={BAND_TONE[v] ?? "neutral"} dot={false}>{v}</Badge>;
}
