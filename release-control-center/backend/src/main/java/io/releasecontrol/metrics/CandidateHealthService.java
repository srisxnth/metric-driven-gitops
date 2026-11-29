package io.releasecontrol.metrics;

import io.releasecontrol.analysis.*;
import io.releasecontrol.simulation.SyntheticTelemetry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Evaluates the three release gates for one candidate revision, using exactly the queries that the
 * Argo Rollouts AnalysisTemplate runs (REQ-F06).
 */
@Service
public class CandidateHealthService {
    private final MetricsGateway metrics;
    private final GatePolicy policy;
    private final SyntheticTelemetry synthetic;

    public CandidateHealthService(MetricsGateway metrics, GatePolicy policy, ObjectProvider<SyntheticTelemetry> synthetic) {
        this.metrics = metrics;
        this.policy = policy;
        this.synthetic = synthetic.getIfAvailable();
    }

    public record CandidateHealth(String namespace, String candidateHash, List<GateResult> gates, GateStatus verdict) {}

    public CandidateHealth evaluate(String namespace, String candidateHash) {
        String w = policy.window();
        List<GateDefinition> defs = policy.gates();
        if (synthetic != null && !metrics.reachable()) {
            List<GateResult> r = List.of(
                    GateEvaluator.evaluate(defs.get(0), synthetic.httpSuccess()),
                    GateEvaluator.evaluate(defs.get(1), synthetic.p95()),
                    GateEvaluator.evaluate(defs.get(2), synthetic.transactionSuccess()));
            return new CandidateHealth(namespace, candidateHash, r, GateEvaluator.verdict(r));
        }

        Long requestSamples = asLong(metrics.query(CandidateQueries.requestSamples(namespace, candidateHash, w), w));
        Long txSamples = asLong(metrics.query(CandidateQueries.transactionSamples(namespace, candidateHash, w), w));

        MetricReading http = scale(metrics.query(CandidateQueries.httpSuccessRatio(namespace, candidateHash, w), w), 100, requestSamples);
        MetricReading p95 = scale(metrics.query(CandidateQueries.p95Seconds(namespace, candidateHash, w), w), 1000, requestSamples);
        MetricReading tx = scale(metrics.query(CandidateQueries.transactionSuccessRatio(namespace, candidateHash, w), w), 100, txSamples);

        List<GateResult> results = List.of(
                GateEvaluator.evaluate(defs.get(0), http),
                GateEvaluator.evaluate(defs.get(1), p95),
                GateEvaluator.evaluate(defs.get(2), tx));
        return new CandidateHealth(namespace, candidateHash, results, GateEvaluator.verdict(results));
    }

    private static Long asLong(MetricReading r) {
        return r.value() == null || r.value().isNaN() ? 0L : Math.round(r.value());
    }

    private static MetricReading scale(MetricReading r, double factor, Long samples) {
        Double v = r.value() == null ? null : r.value() * factor;
        if (v != null && !v.isNaN() && !v.isInfinite()) v = Math.round(v * 100.0) / 100.0;
        return new MetricReading(v, samples, r.query(), r.window(), r.observedAt());
    }
}
