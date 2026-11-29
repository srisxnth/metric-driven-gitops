package io.releasecontrol.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

@Service
public class AuditService {
    private static final Logger LOG = LoggerFactory.getLogger("AUDIT");
    private final AuditRepository repo;
    private final Clock clock;

    public AuditService(AuditRepository repo, Clock clock) {
        this.repo = repo;
        this.clock = clock;
    }

    /** Runs in its own transaction so rejected actions are audited too. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public AuditEvent record(String actor, String action, String target, String revision, String outcome, String detail) {
        LOG.info("actor={} action={} target={} revision={} outcome={} detail={}", actor, action, target, revision, outcome, detail);
        return repo.save(new AuditEvent(clock.instant(), actor, action, target, revision, outcome,
                detail == null ? null : detail.substring(0, Math.min(detail.length(), 1000))));
    }

    @Transactional(readOnly = true)
    public List<AuditEvent> recent() { return repo.findTop100ByOrderByAtDesc(); }
}
