package io.releasecontrol.dora;

import jakarta.persistence.*;

import java.time.Duration;
import java.time.Instant;

/**
 * A deployment attempt with a unique id, commit/image identity and terminal status (REQ-D03).
 * The id is the natural key {@code namespace/rollout/podTemplateHash}, which makes ingestion idempotent.
 */
@Entity
@Table(name = "deployment_event")
public class DeploymentEvent {
    @Id
    @Column(name = "deployment_id", length = 200)
    private String deploymentId;

    @Column(nullable = false)
    private String service;

    @Column(nullable = false)
    private String environment;

    private String version;

    @Column(name = "commit_sha")
    private String commitSha;

    @Column(name = "image_ref", length = 512)
    private String imageRef;

    @Column(name = "commit_time")
    private Instant commitTime;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "finished_at", nullable = false)
    private Instant finishedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeploymentStatus status;

    @Column(nullable = false)
    private String source;

    protected DeploymentEvent() {}

    public DeploymentEvent(String deploymentId, String service, String environment, String version, String commitSha,
                           String imageRef, Instant commitTime, Instant startedAt, Instant finishedAt,
                           DeploymentStatus status, String source) {
        this.deploymentId = deploymentId;
        this.service = service;
        this.environment = environment;
        this.version = version;
        this.commitSha = commitSha;
        this.imageRef = imageRef;
        this.commitTime = commitTime;
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
        this.status = status;
        this.source = source;
    }

    /** Change lead time: commit to successful deployment, or null when the commit time is unknown. */
    public Duration leadTime() {
        if (commitTime == null || finishedAt == null || finishedAt.isBefore(commitTime)) return null;
        return Duration.between(commitTime, finishedAt);
    }

    public String getDeploymentId() { return deploymentId; }
    public String getService() { return service; }
    public String getEnvironment() { return environment; }
    public String getVersion() { return version; }
    public String getCommitSha() { return commitSha; }
    public String getImageRef() { return imageRef; }
    public Instant getCommitTime() { return commitTime; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getFinishedAt() { return finishedAt; }
    public DeploymentStatus getStatus() { return status; }
    public String getSource() { return source; }
}
