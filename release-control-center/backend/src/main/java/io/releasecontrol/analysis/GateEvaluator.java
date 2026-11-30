package io.releasecontrol.analysis;

import java.util.List;

/**
 * Pure, deterministic gate evaluation (report §3.7: release decisions are rule-based and reproducible).
 * <p>Rules, verified by T-01..T-04:</p>
 * <ul>
 *   <li>boundaries are inclusive: 98% passes a >=98% gate and 500 ms passes a <=500 ms gate;</li>
 *   <li>no data, NaN, infinities and insufficient samples are INCONCLUSIVE, never PASS;</li>
 *   <li>a release verdict is PASS only if every gate passes; any FAIL makes it FAIL.</li>
 * </ul>
 */
public final class GateEvaluator {
    private GateEvaluator() {}

    public static GateResult evaluate(GateDefinition gate, MetricReading reading) {
        if (reading == null || reading.value() == null) {
            return new GateResult(gate, reading, GateStatus.INCONCLUSIVE, null, "No data returned for the candidate");
        }
        double v = reading.value();
        if (Double.isNaN(v) || Double.isInfinite(v)) {
            return new GateResult(gate, reading, GateStatus.INCONCLUSIVE, null, "Query returned NaN/Inf (zero denominator)");
        }
        Long samples = reading.sampleCount();
        if (gate.minSamples() > 0 && (samples == null || samples < gate.minSamples())) {
            return new GateResult(gate, reading, GateStatus.INCONCLUSIVE, null,
                    "Insufficient samples: " + (samples == null ? "unknown" : samples) + " < " + gate.minSamples());
        }
        boolean ok = gate.comparison().satisfied(v, gate.threshold());
        double margin = gate.comparison() == Comparison.AT_LEAST ? v - gate.threshold() : gate.threshold() - v;
        String reason = ok
                ? String.format("%.2f%s %s %.2f%s", v, gate.unit(), gate.comparison().symbol(), gate.threshold(), gate.unit())
                : String.format("Breach: %.2f%s violates %s %.2f%s", v, gate.unit(), gate.comparison().symbol(), gate.threshold(), gate.unit());
        return new GateResult(gate, reading, ok ? GateStatus.PASS : GateStatus.FAIL, round(margin), reason);
    }

    public static GateStatus verdict(List<GateResult> results) {
        if (results == null || results.isEmpty()) return GateStatus.INCONCLUSIVE;
        if (results.stream().anyMatch(r -> r.status() == GateStatus.FAIL)) return GateStatus.FAIL;
        if (results.stream().allMatch(r -> r.status() == GateStatus.PASS)) return GateStatus.PASS;
        return GateStatus.INCONCLUSIVE;
    }

    private static double round(double d) { return Math.round(d * 100.0) / 100.0; }
}
