package io.releasecontrol.api;

import io.releasecontrol.audit.AuditService;
import io.releasecontrol.rollout.RolloutView;
import io.releasecontrol.security.Actor;
import io.releasecontrol.simulation.SimulatedController;
import io.releasecontrol.simulation.SyntheticTelemetry;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.web.bind.annotation.*;

/** Lab-only endpoints, present only in simulation mode. */
@RestController
@RequestMapping("/api/v1/simulation")
@ConditionalOnBean(SimulatedController.class)
public class SimulationController {
    private final SimulatedController sim;
    private final SyntheticTelemetry synthetic;
    private final AuditService audit;

    public SimulationController(SimulatedController sim, SyntheticTelemetry synthetic, AuditService audit) {
        this.sim = sim;
        this.synthetic = synthetic;
        this.audit = audit;
    }

    public record StartRequest(String tag) {}

    @PostMapping("/candidates")
    public RolloutView start(@RequestBody(required = false) StartRequest req) {
        RolloutView v = sim.startCandidate(req == null ? null : req.tag());
        audit.record(Actor.current(), "simulation.start-candidate", "default/cloudcart-backend", v.candidateHash(), "OK", null);
        return v;
    }

    public record FaultRequest(SyntheticTelemetry.Fault fault) {}

    /** Only affects synthetic telemetry (used when Prometheus is unreachable). */
    @PostMapping("/synthetic-fault")
    public FaultRequest fault(@RequestBody FaultRequest req) {
        synthetic.setFault(req.fault());
        audit.record(Actor.current(), "simulation.synthetic-fault", "synthetic-telemetry", null, "OK", String.valueOf(req.fault()));
        return new FaultRequest(synthetic.fault());
    }
}
