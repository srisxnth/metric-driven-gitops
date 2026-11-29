package io.releasecontrol.api;

import io.releasecontrol.rollout.RolloutAction;
import io.releasecontrol.rollout.RolloutService;
import io.releasecontrol.security.Actor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/rollouts")
public class RolloutController {
    private final RolloutService rollouts;

    public RolloutController(RolloutService rollouts) { this.rollouts = rollouts; }

    @GetMapping
    public List<RolloutService.RolloutDetail> list() {
        return rollouts.list().stream().map(rollouts::toDetail).toList();
    }

    @GetMapping("/{namespace}/{name}")
    public RolloutService.RolloutDetail get(@PathVariable String namespace, @PathVariable String name) {
        return rollouts.detail(namespace, name);
    }

    /** POST /api/v1/rollouts/{ns}/{name}/{promote|pause|resume|abort|retry} (OPERATOR only). */
    @PostMapping("/{namespace}/{name}/{action}")
    public RolloutService.RolloutDetail act(@PathVariable String namespace, @PathVariable String name, @PathVariable String action) {
        RolloutAction a;
        try {
            a = RolloutAction.parse(action);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown action '" + action + "'. Use promote, pause, resume, abort or retry.");
        }
        return rollouts.act(namespace, name, a, Actor.current());
    }
}
