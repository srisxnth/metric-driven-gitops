package io.cloudcart.api;

import io.cloudcart.fault.FaultController;
import io.cloudcart.fault.FaultMode;
import io.cloudcart.fault.FaultState;
import io.cloudcart.security.OperatorTokenGuard;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.List;

/** Fault-control API: reads are open, writes need the operator token (REQ-S01, REQ-S03). */
@RestController
@RequestMapping("/api/v1/faults")
public class FaultLabController {
    private final FaultController faults;
    private final OperatorTokenGuard guard;

    public FaultLabController(FaultController faults, OperatorTokenGuard guard) {
        this.faults = faults;
        this.guard = guard;
    }

    @GetMapping
    public FaultState state() { return faults.state(); }

    @GetMapping("/modes")
    public List<FaultController.FaultModeInfo> modes() { return faults.catalogue(); }

    public record ActivateRequest(@NotNull FaultMode mode, Integer durationSeconds) {}

    @PutMapping
    public FaultState activate(@RequestBody ActivateRequest req,
                               @RequestHeader(value = OperatorTokenGuard.HEADER, required = false) String token,
                               @RequestHeader(value = OperatorTokenGuard.ACTOR_HEADER, required = false) String actor) {
        guard.check(token);
        Duration d = req.durationSeconds() == null ? null : Duration.ofSeconds(req.durationSeconds());
        return faults.activate(req.mode(), d, actorOf(actor));
    }

    @PostMapping("/reset")
    public FaultState reset(@RequestHeader(value = OperatorTokenGuard.HEADER, required = false) String token,
                            @RequestHeader(value = OperatorTokenGuard.ACTOR_HEADER, required = false) String actor) {
        guard.check(token);
        return faults.reset(actorOf(actor));
    }

    private static String actorOf(String a) {
        if (a == null || a.isBlank()) return "operator";
        String clean = a.replaceAll("[^A-Za-z0-9@._:-]", "");
        return clean.isEmpty() ? "operator" : clean.substring(0, Math.min(clean.length(), 64));
    }
}
