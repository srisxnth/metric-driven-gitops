package io.releasecontrol.dora;

import java.time.Instant;
import java.util.List;

/**
 * DORA-style metrics for one service and window (report §7.4). Every value carries its denominator so the
 * dashboard can be reconciled with the underlying events (§6.4, Appendix I step 8). A null value means
 * "no data in window", never zero.
 */
public record DoraReport(
        Instant from,
        Instant to,
        double windowDays,
        long deployments,
        long successfulDeployments,
        long failedDeployments,
        long recoveries,
        Double deploymentFrequencyPerDay,
        Double leadTimeMedianHours,
        Double leadTimeMeanHours,
        Double changeFailureRatePercent,
        Double meanTimeToRecoveryMinutes,
        Classification classification,
        List<String> definitions) {

    public record Classification(String deploymentFrequency, String leadTime, String changeFailureRate,
                                 String timeToRecovery, String note) {}
}
