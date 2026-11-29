package io.releasecontrol.tracking;

import io.releasecontrol.dora.*;
import io.releasecontrol.rollout.RolloutGateway;
import io.releasecontrol.rollout.RolloutPhase;
import io.releasecontrol.rollout.RolloutView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Converts controller-confirmed rollout transitions into DORA events (ADR-05: event-based DORA).
 * <ul>
 *   <li>candidate reaches HEALTHY as the new stable revision -> SUCCEEDED deployment;</li>
 *   <li>candidate ABORTED/DEGRADED -> FAILED deployment + recovery (detected at abort);</li>
 *   <li>stable revision serving 100% after an abort -> recovery restored.</li>
 * </ul>
 * Deployment ids are {@code ns/name/podHash}, so repeated observations never create duplicates (T-05, R-03).
 */
@Component
public class ReleaseTracker {
    private static final Logger log = LoggerFactory.getLogger(ReleaseTracker.class);
    private final RolloutGateway gateway;
    private final DoraService dora;
    private final Clock clock;
    private final Map<String, Instant> canaryStartedAt = new ConcurrentHashMap<>();
    private final Map<String, String> lastStableHash = new ConcurrentHashMap<>();

    public ReleaseTracker(RolloutGateway gateway, DoraService dora, Clock clock) {
        this.gateway = gateway;
        this.dora = dora;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${rcc.tracking.interval:PT5S}", initialDelayString = "${rcc.tracking.initial-delay:PT5S}")
    public void poll() {
        try {
            gateway.list().forEach(this::observe);
        } catch (RuntimeException e) {
            log.warn("Release tracking poll failed: {}", e.getMessage());
        }
    }

    void observe(RolloutView v) {
        String key = v.namespace() + "/" + v.name();
        Instant now = clock.instant();
        if (v.canaryInProgress()) canaryStartedAt.putIfAbsent(key + "/" + v.candidateHash(), now);

        String previousStable = lastStableHash.put(key, v.stableHash() == null ? "" : v.stableHash());

        // Success: stable hash moved to a new revision and the rollout is healthy.
        if (v.phase() == RolloutPhase.HEALTHY && !v.canaryInProgress() && v.stableHash() != null
                && previousStable != null && !previousStable.isEmpty() && !previousStable.equals(v.stableHash())) {
            record(v, v.stableHash(), DeploymentStatus.SUCCEEDED, now);
        }

        // Failure: candidate aborted by analysis (or manually) -> failed deployment and open recovery.
        if ((v.phase() == RolloutPhase.ABORTED || v.phase() == RolloutPhase.DEGRADED) && v.candidateHash() != null
                && !v.candidateHash().equals(v.stableHash())) {
            String id = record(v, v.candidateHash(), DeploymentStatus.FAILED, now);
            if (id != null) {
                dora.recordRecovery(new RecoveryEvent(id, now, null,
                        v.message() == null ? "Rollout aborted" : v.message()));
                if (v.traffic() != null && v.traffic().stablePercent() == 100) dora.markRestored(id, clock.instant());
            }
        }

        // Restoration: once stable serves 100% again, close any open recovery for this rollout.
        if (v.traffic() != null && v.traffic().stablePercent() == 100) {
            for (RecoveryEvent r : dora.openRecoveries()) {
                if (r.getDeploymentId().startsWith(key + "/")) dora.markRestored(r.getDeploymentId(), now);
            }
        }
    }

    private String record(RolloutView v, String hash, DeploymentStatus status, Instant now) {
        String key = v.namespace() + "/" + v.name();
        String id = key + "/" + hash;
        try {
            DoraService.IngestResult r = dora.record(new DeploymentEvent(id, v.name(), v.namespace(),
                    v.annotation(ReleaseAnnotations.VERSION), v.annotation(ReleaseAnnotations.COMMIT_SHA),
                    status == DeploymentStatus.SUCCEEDED ? v.stableImage() : v.candidateImage(),
                    parse(v.annotation(ReleaseAnnotations.COMMIT_TIME)), canaryStartedAt.get(id), now, status, "controller"));
            if (r == DoraService.IngestResult.CREATED) log.info("Recorded {} deployment {}", status, id);
            return id;
        } catch (DuplicateTerminalEventException e) {
            log.debug("Ignoring conflicting terminal observation: {}", e.getMessage());
            return null;
        }
    }

    private static Instant parse(String s) {
        try { return s == null || s.isBlank() ? null : Instant.parse(s); } catch (DateTimeParseException e) { return null; }
    }
}
