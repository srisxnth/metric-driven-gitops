package io.releasecontrol.analysis;

import java.util.Objects;

/**
 * A deterministic quality gate (report Table 3.2). The same thresholds are rendered into the Argo Rollouts
 * AnalysisTemplate, so the dashboard and the controller apply one policy.
 *
 * @param id          stable identifier, e.g. http-success
 * @param name        operator-facing name
 * @param unit        display unit: "%" or "ms"
 * @param comparison  direction of the threshold
 * @param threshold   threshold in display units
 * @param minSamples  minimum request/transaction samples before a verdict is allowed
 * @param requirement requirement id this gate verifies (traceability)
 */
public record GateDefinition(String id, String name, String unit, Comparison comparison, double threshold,
                             long minSamples, String requirement) {
    public GateDefinition {
        Objects.requireNonNull(id);
        Objects.requireNonNull(comparison);
        if (minSamples < 0) throw new IllegalArgumentException("minSamples must be >= 0");
    }

    public static GateDefinition httpSuccess(double minPercent, long minSamples) {
        return new GateDefinition("http-success", "HTTP success", "%", Comparison.AT_LEAST, minPercent, minSamples, "REQ-Q01");
    }

    public static GateDefinition p95Latency(double maxMillis, long minSamples) {
        return new GateDefinition("p95-latency", "P95 latency", "ms", Comparison.AT_MOST, maxMillis, minSamples, "REQ-Q02");
    }

    public static GateDefinition transactionSuccess(double minPercent, long minSamples) {
        return new GateDefinition("transaction-success", "Transaction success", "%", Comparison.AT_LEAST, minPercent, minSamples, "REQ-Q03");
    }
}
