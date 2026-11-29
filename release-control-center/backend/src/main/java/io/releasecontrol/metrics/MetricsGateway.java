package io.releasecontrol.metrics;

import io.releasecontrol.analysis.MetricReading;

/** Port to the telemetry backend (Prometheus). */
public interface MetricsGateway {
    /** Executes an instant query; returns a reading with null value when there is no series. */
    MetricReading query(String promql, String window);

    boolean reachable();
}
