package io.releasecontrol.simulation;

import io.releasecontrol.analysis.MetricReading;

import java.time.Clock;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Fallback telemetry for the simulation profile when no Prometheus is reachable (e.g. running the jar alone).
 * Clearly labelled "synthetic" in every reading's query field so it can never be mistaken for real evidence.
 */
public class SyntheticTelemetry {
    public enum Fault { NORMAL, HIGH_LATENCY, HTTP_ERRORS, TRANSACTION_FAILURE }

    private final AtomicReference<Fault> fault = new AtomicReference<>(Fault.NORMAL);
    private final Clock clock;

    public SyntheticTelemetry(Clock clock) { this.clock = clock; }

    public Fault fault() { return fault.get(); }

    public void setFault(Fault f) { fault.set(f == null ? Fault.NORMAL : f); }

    private static double jitter(double base, double spread) {
        return Math.round((base + ThreadLocalRandom.current().nextDouble(-spread, spread)) * 100.0) / 100.0;
    }

    public MetricReading httpSuccess() {
        double v = fault.get() == Fault.HTTP_ERRORS ? jitter(50.0, 3) : jitter(99.8, 0.15);
        return new MetricReading(v, 600L, "synthetic:http-success", "2m", clock.instant());
    }

    public MetricReading p95() {
        double v = fault.get() == Fault.HIGH_LATENCY ? jitter(2510, 15) : jitter(145, 12);
        return new MetricReading(v, 600L, "synthetic:p95-latency", "2m", clock.instant());
    }

    public MetricReading transactionSuccess() {
        double v = fault.get() == Fault.TRANSACTION_FAILURE ? 0.0 : jitter(99.5, 0.3);
        return new MetricReading(Math.min(100, v), 120L, "synthetic:transaction-success", "2m", clock.instant());
    }
}
