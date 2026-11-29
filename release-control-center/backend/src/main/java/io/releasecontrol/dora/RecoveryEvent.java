package io.releasecontrol.dora;

import jakarta.persistence.*;

import java.time.Duration;
import java.time.Instant;

/** Links a failed deployment to its detection and restoration timestamps (REQ-D04). */
@Entity
@Table(name = "recovery_event")
public class RecoveryEvent {
    @Id
    @Column(name = "deployment_id", length = 200)
    private String deploymentId;

    @Column(name = "detected_at", nullable = false)
    private Instant detectedAt;

    @Column(name = "restored_at")
    private Instant restoredAt;

    @Column(length = 512)
    private String cause;

    protected RecoveryEvent() {}

    public RecoveryEvent(String deploymentId, Instant detectedAt, Instant restoredAt, String cause) {
        this.deploymentId = deploymentId;
        this.detectedAt = detectedAt;
        this.restoredAt = restoredAt;
        this.cause = cause;
    }

    public Duration timeToRestore() {
        if (restoredAt == null || restoredAt.isBefore(detectedAt)) return null;
        return Duration.between(detectedAt, restoredAt);
    }

    public void markRestored(Instant at) {
        if (this.restoredAt == null) this.restoredAt = at;
    }

    public String getDeploymentId() { return deploymentId; }
    public Instant getDetectedAt() { return detectedAt; }
    public Instant getRestoredAt() { return restoredAt; }
    public String getCause() { return cause; }
}
