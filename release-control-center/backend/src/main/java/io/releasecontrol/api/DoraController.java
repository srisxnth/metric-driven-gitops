package io.releasecontrol.api;

import io.releasecontrol.dora.*;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
public class DoraController {
    private final DoraService dora;

    public DoraController(DoraService dora) { this.dora = dora; }

    @GetMapping("/api/v1/dora")
    public DoraReport report(@RequestParam(defaultValue = "7") int days) {
        if (days < 1 || days > 365) throw new IllegalArgumentException("days must be within 1..365");
        return dora.report(days);
    }

    @GetMapping("/api/v1/dora/trend")
    public List<DoraService.TrendPoint> trend(@RequestParam(defaultValue = "8") int weeks) {
        if (weeks < 1 || weeks > 52) throw new IllegalArgumentException("weeks must be within 1..52");
        return dora.weeklyTrend(weeks);
    }

    @GetMapping("/api/v1/dora/deployments")
    public List<DeploymentEvent> deployments() { return dora.recent(); }

    /** CI / external ingestion. Idempotent on deploymentId (REQ-Q06). */
    public record DeploymentIn(String deploymentId, String service, String environment, String version, String commitSha,
                               String imageRef, Instant commitTime, Instant startedAt, Instant finishedAt,
                               DeploymentStatus status) {}

    public record IngestOut(String deploymentId, DoraService.IngestResult result) {}

    @PostMapping("/api/v1/events/deployments")
    public IngestOut ingest(@RequestBody DeploymentIn in) {
        if (in.deploymentId() == null || in.deploymentId().isBlank()) throw new IllegalArgumentException("deploymentId is required");
        if (in.status() == null || in.finishedAt() == null) throw new IllegalArgumentException("status and finishedAt are required");
        if (in.commitTime() != null && in.finishedAt().isBefore(in.commitTime()))
            throw new IllegalArgumentException("finishedAt precedes commitTime (timestamp ordering check)");
        DoraService.IngestResult r = dora.record(new DeploymentEvent(in.deploymentId(), orDefault(in.service(), "cloudcart-backend"),
                orDefault(in.environment(), "default"), in.version(), in.commitSha(), in.imageRef(), in.commitTime(),
                in.startedAt(), in.finishedAt(), in.status(), "api"));
        return new IngestOut(in.deploymentId(), r);
    }

    public record RecoveryIn(String deploymentId, Instant detectedAt, Instant restoredAt, String cause) {}

    @PostMapping("/api/v1/events/recoveries")
    public IngestOut recovery(@RequestBody RecoveryIn in) {
        if (in.detectedAt() == null) throw new IllegalArgumentException("detectedAt is required");
        if (in.restoredAt() != null && in.restoredAt().isBefore(in.detectedAt()))
            throw new IllegalArgumentException("restoredAt precedes detectedAt");
        return new IngestOut(in.deploymentId(), dora.recordRecovery(new RecoveryEvent(in.deploymentId(), in.detectedAt(),
                in.restoredAt(), in.cause())));
    }

    private static String orDefault(String v, String d) { return v == null || v.isBlank() ? d : v; }
}
