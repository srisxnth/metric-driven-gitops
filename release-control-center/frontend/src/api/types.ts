/** Mirrors the Release Control Center REST contract (io.releasecontrol.api). */

export type GateStatus = "PASS" | "FAIL" | "INCONCLUSIVE";
export type RolloutPhase = "HEALTHY" | "PROGRESSING" | "PAUSED" | "DEGRADED" | "ABORTED" | "UNKNOWN";
export type RolloutAction = "PROMOTE" | "PAUSE" | "RESUME" | "ABORT" | "RETRY";
export type StageStatus = "PASSED" | "ACTIVE" | "PENDING" | "FAILED";

export interface GateDefinition {
  id: string; name: string; unit: "%" | "ms"; comparison: "AT_LEAST" | "AT_MOST";
  threshold: number; minSamples: number; requirement: string;
}
export interface MetricReading { value: number | null; sampleCount: number | null; query: string; window: string; observedAt: string }
export interface GateResult { gate: GateDefinition; reading: MetricReading | null; status: GateStatus; margin: number | null; reason: string }
export interface CandidateHealth { namespace: string; candidateHash: string; gates: GateResult[]; verdict: GateStatus }

export interface StageView { index: number; weight: number; status: StageStatus }
export interface TrafficSplit { stablePercent: number; canaryPercent: number; source: string }
export interface Measurement { metric: string; phase: string; value: string; finishedAt: string }
export interface AnalysisRun { name: string; phase: string; startedAt: string | null; message: string | null; measurements: Measurement[] }
export interface RolloutEvent { at: string; type: string; reason: string; message: string }

export interface Rollout {
  namespace: string; name: string; phase: RolloutPhase; message: string | null;
  stableImage: string | null; candidateImage: string | null; stableHash: string | null; candidateHash: string | null;
  currentStep: number; totalSteps: number; stages: StageView[]; traffic: TrafficSplit; revision: string | null;
  analysis: AnalysisRun | null; events: RolloutEvent[]; annotations: Record<string, string>; observedAt: string;
}
export interface RolloutDetail { rollout: Rollout; allowedActions: RolloutAction[]; health: CandidateHealth | null }

export interface Application {
  name: string; project: string; repoUrl: string; path: string; targetRevision: string; syncedRevision: string | null;
  syncStatus: string; healthStatus: string; reconciledAt: string | null;
}

export interface DoraReport {
  from: string; to: string; windowDays: number; deployments: number; successfulDeployments: number; failedDeployments: number;
  recoveries: number; deploymentFrequencyPerDay: number | null; leadTimeMedianHours: number | null; leadTimeMeanHours: number | null;
  changeFailureRatePercent: number | null; meanTimeToRecoveryMinutes: number | null;
  classification: { deploymentFrequency: string; leadTime: string; changeFailureRate: string; timeToRecovery: string; note: string };
  definitions: string[];
}
export interface TrendPoint { weekStart: string; report: DoraReport }
export interface DeploymentEvent {
  deploymentId: string; service: string; environment: string; version: string | null; commitSha: string | null;
  imageRef: string | null; commitTime: string | null; startedAt: string | null; finishedAt: string; status: "SUCCEEDED" | "FAILED"; source: string;
}

export interface Overview {
  managedApplications: number; healthyApplications: number; activeRollouts: number; abortedRollouts: number;
  applications: Application[]; rollouts: RolloutDetail[]; dora: DoraReport;
  connectivity: { rolloutController: boolean; gitops: boolean; prometheus: boolean; mode: "SIMULATION" | "KUBERNETES" };
  clusterLabel: string;
}

export interface Settings {
  mode: string; clusterLabel: string; gitopsRepository: string; gitopsPath: string; argoCdUrl: string; argoCdTokenConfigured: boolean;
  prometheusUrl: string; cloudCartUrl: string; namespaces: string[];
  gates: { httpSuccessMinPercent: number; p95MaxMillis: number; transactionSuccessMinPercent: number; minRequestSamples: number;
    minTransactionSamples: number; window: string; failureLimit: number };
  version: string; stack: string;
}

export interface AuditEvent { id: number; at: string; actor: string; action: string; target: string; revision: string | null; outcome: string; detail: string | null }
export interface Me { username: string; roles: string[] }
