import { Badge, Callout, Card, KeyValue, PageHeader, Skeleton } from "@gitops/design-system";
import { api } from "../api/client";
import { usePoll } from "../api/usePoll";

export function Settings() {
  const { data, error } = usePoll(api.settings, 60000);
  return (
    <>
      <PageHeader title="Settings" description="Integration endpoints and release policy. Secrets are held server-side and never shown here." />
      {error && <Callout tone="danger">{error.message}</Callout>}
      {!data ? <Card><Skeleton height={200} /></Card> : (
        <div className="ds-grid ds-grid-2">
          <Card title="Integrations">
            <KeyValue items={[
              ["Mode", <Badge key="m" tone={data.mode === "KUBERNETES" ? "success" : "warning"} dot={false}>{data.mode.toLowerCase()}</Badge>],
              ["Cluster", <span key="c" className="mono">{data.clusterLabel}</span>],
              ["Argo CD", <span key="a" className="mono">{data.argoCdUrl}</span>],
              ["Argo CD token", data.argoCdTokenConfigured ? "Configured (hidden)" : "Not configured"],
              ["Prometheus", <span key="p" className="mono">{data.prometheusUrl}</span>],
              ["CloudCart", <span key="cc" className="mono">{data.cloudCartUrl}</span>],
              ["Namespaces", <span key="n" className="mono">{data.namespaces.join(", ")}</span>],
            ]} />
          </Card>
          <Card title="GitOps source">
            <KeyValue items={[
              ["Repository", <span key="r" className="mono">{data.gitopsRepository}</span>],
              ["Path", <span key="p" className="mono">{data.gitopsPath}</span>],
              ["Control center", <span key="v" className="mono">v{data.version}</span>],
              ["Stack", data.stack],
            ]} />
          </Card>
          <Card title="Release policy" description="Identical to argo-rollouts/analysis-template.yaml">
            <KeyValue items={[
              ["HTTP success", <span key="h" className="mono">≥ {data.gates.httpSuccessMinPercent}%</span>],
              ["P95 latency", <span key="l" className="mono">≤ {data.gates.p95MaxMillis} ms</span>],
              ["Transaction success", <span key="t" className="mono">≥ {data.gates.transactionSuccessMinPercent}%</span>],
              ["Minimum samples", <span key="s" className="mono">{data.gates.minRequestSamples} requests · {data.gates.minTransactionSamples} orders</span>],
              ["Query window", <span key="w" className="mono">{data.gates.window}</span>],
              ["Failure limit", <span key="f" className="mono">{data.gates.failureLimit}</span>],
              ["No data", "Inconclusive → rollout pauses (no blind promotion)"],
            ]} />
          </Card>
        </div>
      )}
    </>
  );
}
