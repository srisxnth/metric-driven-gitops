package io.releasecontrol.dora;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Pure DORA-style aggregation with the definitions stated in report §7.4 (ADR-05, REQ-F11, REQ-Q06):
 * <ul>
 *   <li>Deployment frequency = distinct successful deployments / days in window.</li>
 *   <li>Change lead time = median (and mean) of commit-to-deploy for successful deployments with a known commit time.</li>
 *   <li>Change failure rate = 100 x distinct failed deployments / distinct deployments; always within 0-100%.</li>
 *   <li>Time to recovery = mean of detection-to-restoration for recoveries detected in the window.</li>
 * </ul>
 * Duplicate events for the same deployment id are counted once (T-05). Zero denominators yield null (T-04 analogue).
 */
public final class DoraCalculator {
    private DoraCalculator() {}

    public static final List<String> DEFINITIONS = List.of(
            "Deployment frequency: distinct successful deployments divided by days in the reporting window.",
            "Change lead time: median commit-to-deployment time of successful deployments (mean also shown).",
            "Change failure rate: 100 x distinct failed deployments / distinct deployments in the window (0-100%).",
            "Time to recovery (project convention 'MTTR'): mean time from failure detection (rollout abort) to restored stable service.",
            "Window is half-open [from, to) on deployment finish time; recoveries are attributed by detection time.");

    public static DoraReport compute(Collection<DeploymentEvent> events, Collection<RecoveryEvent> recoveries,
                                     Instant from, Instant to) {
        if (!to.isAfter(from)) throw new IllegalArgumentException("window end must be after start");
        double days = Duration.between(from, to).toMillis() / 86_400_000.0;

        // Deduplicate by deployment id. If a (corrupt) source sends conflicting outcomes, FAILED wins: a failure
        // must never be hidden by a later duplicate (conservative reporting).
        Map<String, DeploymentEvent> distinct = events.stream()
                .filter(e -> !e.getFinishedAt().isBefore(from) && e.getFinishedAt().isBefore(to))
                .collect(Collectors.toMap(DeploymentEvent::getDeploymentId, Function.identity(),
                        (a, b) -> a.getStatus() == DeploymentStatus.FAILED ? a : b, LinkedHashMap::new));

        long total = distinct.size();
        List<DeploymentEvent> ok = distinct.values().stream().filter(e -> e.getStatus() == DeploymentStatus.SUCCEEDED).toList();
        long failed = total - ok.size();

        Double df = round(ok.size() / days);

        List<Double> leadHours = ok.stream().map(DeploymentEvent::leadTime).filter(Objects::nonNull)
                .map(d -> d.toMillis() / 3_600_000.0).sorted().toList();
        Double leadMedian = leadHours.isEmpty() ? null : round(median(leadHours));
        Double leadMean = leadHours.isEmpty() ? null : round(leadHours.stream().mapToDouble(Double::doubleValue).average().orElseThrow());

        Double cfr = total == 0 ? null : round(100.0 * failed / total);

        Map<String, RecoveryEvent> rec = recoveries.stream()
                .filter(r -> !r.getDetectedAt().isBefore(from) && r.getDetectedAt().isBefore(to))
                .collect(Collectors.toMap(RecoveryEvent::getDeploymentId, Function.identity(), (a, b) -> a));
        List<Double> restoreMinutes = rec.values().stream().map(RecoveryEvent::timeToRestore).filter(Objects::nonNull)
                .map(d -> d.toMillis() / 60_000.0).toList();
        Double mttr = restoreMinutes.isEmpty() ? null : round(restoreMinutes.stream().mapToDouble(Double::doubleValue).average().orElseThrow());

        return new DoraReport(from, to, round(days), total, ok.size(), failed, restoreMinutes.size(), df, leadMedian, leadMean,
                cfr, mttr, classify(df, leadMedian, cfr, mttr), DEFINITIONS);
    }

    /**
     * Indicative bands modelled on the historical four-key DORA clusters. Shown with an explicit note: the lab is
     * not a production benchmark (report §2.5).
     */
    static DoraReport.Classification classify(Double df, Double leadH, Double cfr, Double mttrMin) {
        String dfc = df == null ? "n/a" : df >= 1 ? "Elite" : df >= 1.0 / 7 ? "High" : df >= 1.0 / 30 ? "Medium" : "Low";
        String ltc = leadH == null ? "n/a" : leadH < 24 ? "Elite" : leadH < 24 * 7 ? "High" : leadH < 24 * 30 ? "Medium" : "Low";
        String cfc = cfr == null ? "n/a" : cfr <= 5 ? "Elite" : cfr <= 10 ? "High" : cfr <= 15 ? "Medium" : "Low";
        String mtc = mttrMin == null ? "n/a" : mttrMin < 60 ? "Elite" : mttrMin < 60 * 24 ? "High" : mttrMin < 60 * 24 * 7 ? "Medium" : "Low";
        return new DoraReport.Classification(dfc, ltc, cfc, mtc,
                "Indicative bands for a controlled lab; not a validated industry performance classification.");
    }

    private static double median(List<Double> sorted) {
        int n = sorted.size();
        return n % 2 == 1 ? sorted.get(n / 2) : (sorted.get(n / 2 - 1) + sorted.get(n / 2)) / 2.0;
    }

    private static Double round(double v) { return Math.round(v * 100.0) / 100.0; }
}
