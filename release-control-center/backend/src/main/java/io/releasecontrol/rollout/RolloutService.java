package io.releasecontrol.rollout;

import io.releasecontrol.audit.AuditService;
import io.releasecontrol.metrics.CandidateHealthService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

/**
 * Application service for operator actions: state-machine check, throttle, controller request, audit,
 * and a re-read of controller state so the UI never shows an assumed result (report §4.4).
 */
@Service
public class RolloutService {
    private final RolloutGateway gateway;
    private final ActionGuard guard;
    private final AuditService audit;
    private final CandidateHealthService health;

    public RolloutService(RolloutGateway gateway, ActionGuard guard, AuditService audit, CandidateHealthService health) {
        this.gateway = gateway;
        this.guard = guard;
        this.audit = audit;
        this.health = health;
    }

    public record RolloutDetail(RolloutView rollout, Set<RolloutAction> allowedActions,
                                CandidateHealthService.CandidateHealth health) {}

    public List<RolloutView> list() { return gateway.list(); }

    public RolloutDetail detail(String ns, String name) {
        RolloutView v = gateway.get(ns, name).orElseThrow(() -> new NotFound(ns + "/" + name));
        return toDetail(v);
    }

    public RolloutDetail toDetail(RolloutView v) {
        String hash = gateway.metricsHash(v);
        return new RolloutDetail(v, RolloutStateMachine.allowed(v.phase(), v.canaryInProgress()),
                hash == null ? null : health.evaluate(v.namespace(), hash));
    }

    public RolloutDetail act(String ns, String name, RolloutAction action, String actor) {
        RolloutView v = gateway.get(ns, name).orElseThrow(() -> new NotFound(ns + "/" + name));
        String target = ns + "/" + name;
        try {
            RolloutStateMachine.check(v.phase(), v.canaryInProgress(), action);
            guard.acquire(ns, name, action);
            gateway.apply(ns, name, action);
        } catch (RuntimeException e) {
            audit.record(actor, "rollout." + action.name().toLowerCase(), target, v.candidateHash(), "REJECTED", e.getMessage());
            throw e;
        }
        audit.record(actor, "rollout." + action.name().toLowerCase(), target, v.candidateHash(), "REQUESTED",
                "phase=" + v.phase() + " step=" + v.currentStep());
        return detail(ns, name);
    }

    public static class NotFound extends RuntimeException {
        public NotFound(String id) { super("Rollout " + id + " not found"); }
    }
}
