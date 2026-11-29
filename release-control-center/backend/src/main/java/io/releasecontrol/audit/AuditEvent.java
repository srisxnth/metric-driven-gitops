package io.releasecontrol.audit;

import jakarta.persistence.*;

import java.time.Instant;

/** Actor / time / action / revision record for every privileged request (REQ-S04, T-18). */
@Entity
@Table(name = "audit_event")
public class AuditEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Instant at;

    @Column(nullable = false)
    private String actor;

    @Column(nullable = false)
    private String action;

    @Column(nullable = false)
    private String target;

    private String revision;

    @Column(nullable = false)
    private String outcome;

    @Column(length = 1024)
    private String detail;

    protected AuditEvent() {}

    public AuditEvent(Instant at, String actor, String action, String target, String revision, String outcome, String detail) {
        this.at = at;
        this.actor = actor;
        this.action = action;
        this.target = target;
        this.revision = revision;
        this.outcome = outcome;
        this.detail = detail;
    }

    public Long getId() { return id; }
    public Instant getAt() { return at; }
    public String getActor() { return actor; }
    public String getAction() { return action; }
    public String getTarget() { return target; }
    public String getRevision() { return revision; }
    public String getOutcome() { return outcome; }
    public String getDetail() { return detail; }
}
