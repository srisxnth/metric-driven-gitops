package io.releasecontrol.dora;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Idempotent ingestion and windowed reporting (report §5.4: normalised event time, idempotent ingestion,
 * recovery records linked to failed deployments).
 */
@Service
public class DoraService {
    private final DeploymentEventRepository deployments;
    private final RecoveryEventRepository recoveries;
    private final Clock clock;

    public DoraService(DeploymentEventRepository deployments, RecoveryEventRepository recoveries, Clock clock) {
        this.deployments = deployments;
        this.recoveries = recoveries;
        this.clock = clock;
    }

    public enum IngestResult { CREATED, UNCHANGED }

    /**
     * Records a terminal deployment event. Re-sending the same event is a no-op; sending a different terminal
     * status for an existing id is rejected so no deployment ever has two outcomes (REQ-Q06).
     */
    @Transactional
    public IngestResult record(DeploymentEvent e) {
        Optional<DeploymentEvent> existing = deployments.findById(e.getDeploymentId());
        if (existing.isPresent()) {
            if (existing.get().getStatus() != e.getStatus()) {
                throw new DuplicateTerminalEventException("Deployment " + e.getDeploymentId() + " already terminated as "
                        + existing.get().getStatus());
            }
            return IngestResult.UNCHANGED;
        }
        deployments.save(e);
        return IngestResult.CREATED;
    }

    @Transactional
    public IngestResult recordRecovery(RecoveryEvent r) {
        if (!deployments.existsById(r.getDeploymentId())) {
            throw new IllegalArgumentException("Recovery must link to a recorded failed deployment: " + r.getDeploymentId());
        }
        DeploymentEvent d = deployments.findById(r.getDeploymentId()).orElseThrow();
        if (d.getStatus() != DeploymentStatus.FAILED) {
            throw new IllegalArgumentException("Deployment " + r.getDeploymentId() + " did not fail; no recovery applies");
        }
        Optional<RecoveryEvent> existing = recoveries.findById(r.getDeploymentId());
        if (existing.isPresent()) {
            if (r.getRestoredAt() != null) existing.get().markRestored(r.getRestoredAt());
            return IngestResult.UNCHANGED;
        }
        recoveries.save(r);
        return IngestResult.CREATED;
    }

    @Transactional
    public void markRestored(String deploymentId, Instant at) {
        recoveries.findById(deploymentId).ifPresent(r -> r.markRestored(at));
    }

    @Transactional(readOnly = true)
    public DoraReport report(Instant from, Instant to) {
        return DoraCalculator.compute(
                deployments.findByFinishedAtGreaterThanEqualAndFinishedAtBeforeOrderByFinishedAtAsc(from, to),
                recoveries.findByDetectedAtGreaterThanEqualAndDetectedAtBefore(from, to), from, to);
    }

    @Transactional(readOnly = true)
    public DoraReport report(int days) {
        Instant to = clock.instant();
        return report(to.minus(Duration.ofDays(days)), to);
    }

    public record TrendPoint(Instant weekStart, DoraReport report) {}

    /** Weekly buckets, oldest first, each computed with the same definitions as the headline cards. */
    @Transactional(readOnly = true)
    public List<TrendPoint> weeklyTrend(int weeks) {
        Instant end = clock.instant().truncatedTo(ChronoUnit.DAYS).plus(1, ChronoUnit.DAYS);
        List<TrendPoint> out = new ArrayList<>();
        for (int i = weeks - 1; i >= 0; i--) {
            Instant to = end.minus(Duration.ofDays(7L * i));
            Instant from = to.minus(Duration.ofDays(7));
            out.add(new TrendPoint(from, report(from, to)));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<DeploymentEvent> recent() { return deployments.findTop20ByOrderByFinishedAtDesc(); }

    @Transactional(readOnly = true)
    public List<RecoveryEvent> openRecoveries() { return recoveries.findByRestoredAtIsNull(); }
}
