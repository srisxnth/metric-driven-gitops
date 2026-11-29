package io.releasecontrol.analysis;

import java.time.Instant;

/**
 * A measured value for one gate. {@code value} is null when the query returned no series, which is
 * deliberately distinct from a legitimate numeric zero (report §6.2).
 *
 * @param value       measured value in display units, or null for no data
 * @param sampleCount number of underlying requests/transactions in the window, or null if unknown
 * @param query       the PromQL actually executed (REQ-Q05: metric source recorded)
 * @param window      rate window, e.g. 2m
 * @param observedAt  evaluation time
 */
public record MetricReading(Double value, Long sampleCount, String query, String window, Instant observedAt) {
    public static MetricReading noData(String query, String window, Instant at) {
        return new MetricReading(null, 0L, query, window, at);
    }
}
