package io.releasecontrol.analysis;

/**
 * @param margin distance from the threshold in display units, positive when inside the limit (Table 7.1)
 * @param reason human-readable explanation, always present for INCONCLUSIVE and FAIL
 */
public record GateResult(GateDefinition gate, MetricReading reading, GateStatus status, Double margin, String reason) {}
