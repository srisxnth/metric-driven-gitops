package io.releasecontrol.rollout;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Rejects rapid repeats of the same action on the same rollout (T-22: action repetition / double clicks).
 */
@Component
public class ActionGuard {
    static final Duration COOLDOWN = Duration.ofSeconds(5);
    private final Map<String, Instant> last = new ConcurrentHashMap<>();
    private final Clock clock;

    public ActionGuard(Clock clock) { this.clock = clock; }

    public void acquire(String namespace, String name, RolloutAction action) {
        String key = namespace + "/" + name + "/" + action;
        Instant now = clock.instant();
        Instant prev = last.get(key);
        if (prev != null && Duration.between(prev, now).compareTo(COOLDOWN) < 0) {
            throw new ActionThrottledException(action + " was already requested for " + namespace + "/" + name
                    + " less than " + COOLDOWN.toSeconds() + "s ago");
        }
        last.put(key, now);
    }

    public static class ActionThrottledException extends RuntimeException {
        public ActionThrottledException(String m) { super(m); }
    }
}
