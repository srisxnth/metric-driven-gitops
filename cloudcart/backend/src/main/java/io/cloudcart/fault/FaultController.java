package io.cloudcart.fault;

import io.cloudcart.config.ReleaseIdentity;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Owns the single active fault for this process. Every change is audited and bounded in time.
 * Implements REQ-F07 (selectable modes), REQ-S03 (lab scoped, reset on exit), REQ-S04 (audit) and T-08.
 */
@Component
public class FaultController {
    private static final Logger AUDIT = LoggerFactory.getLogger("AUDIT");

    private final FaultLabProperties props;
    private final ReleaseIdentity release;
    private final Clock clock;
    private final StressWorkers stress;
    private final AtomicReference<Active> active = new AtomicReference<>(Active.normal());

    private record Active(FaultMode mode, Instant activatedAt, Instant expiresAt, String by) {
        static Active normal() { return new Active(FaultMode.NORMAL, null, null, null); }
    }

    public FaultController(FaultLabProperties props, ReleaseIdentity release, Clock clock,
                           StressWorkers stress, MeterRegistry registry) {
        this.props = props;
        this.release = release;
        this.clock = clock;
        this.stress = stress;
        for (FaultMode m : FaultMode.values()) {
            Gauge.builder("cloudcart.fault.active", () -> active.get().mode() == m ? 1 : 0)
                    .description("1 when the given fault mode is active on this instance")
                    .tag("mode", m.name())
                    .register(registry);
        }
        if (props.enabled() && props.startupMode() != FaultMode.NORMAL) {
            AUDIT.info("action=fault.startup mode={} version={} revision={}",
                    props.startupMode(), release.version(), release.revision());
            active.set(new Active(props.startupMode(), clock.instant(),
                    clock.instant().plus(props.maxDuration()), "startup-config"));
            stress.apply(props.startupMode());
        }
    }

    /** Whether this instance may currently inject faults (lab enabled and, if scoped, a canary pod). */
    public boolean injectionPermitted() {
        if (!props.enabled()) return false;
        if (props.scope() == FaultLabProperties.Scope.ALL) return true;
        return PodRole.read(props.podLabelsFile()).map("canary"::equals).orElse(false);
    }

    public FaultState state() {
        Active a = active.get();
        return new FaultState(a.mode(), a.activatedAt(), a.expiresAt(), a.by(), props.enabled(),
                injectionPermitted(), PodRole.read(props.podLabelsFile()).orElse("unlabelled"), props.scope().name());
    }

    /** The fault that request handling should honour right now (NORMAL if not permitted). */
    public FaultMode effectiveMode() {
        Active a = active.get();
        if (a.mode() == FaultMode.NORMAL) return FaultMode.NORMAL;
        return injectionPermitted() ? a.mode() : FaultMode.NORMAL;
    }

    public synchronized FaultState activate(FaultMode mode, Duration requested, String actor) {
        if (!props.enabled()) {
            throw new FaultLabDisabledException("Fault lab is disabled on this instance (cloudcart.fault-lab.enabled=false)");
        }
        if (mode == FaultMode.NORMAL) return reset(actor);
        if (!injectionPermitted()) {
            throw new FaultLabDisabledException("Fault injection is scoped to canary pods; this pod's role is "
                    + PodRole.read(props.podLabelsFile()).orElse("unlabelled"));
        }
        Duration d = requested == null || requested.isZero() || requested.isNegative() ? props.defaultDuration() : requested;
        if (d.compareTo(props.maxDuration()) > 0) d = props.maxDuration();
        Instant now = clock.instant();
        stress.stop();
        active.set(new Active(mode, now, now.plus(d), actor));
        stress.apply(mode);
        AUDIT.info("action=fault.activate actor={} mode={} durationSeconds={} version={} revision={}",
                actor, mode, d.toSeconds(), release.version(), release.revision());
        return state();
    }

    public synchronized FaultState reset(String actor) {
        FaultMode previous = active.getAndSet(Active.normal()).mode();
        stress.stop();
        AUDIT.info("action=fault.reset actor={} previous={} version={} revision={}",
                actor, previous, release.version(), release.revision());
        return state();
    }

    /** Auto-reset expired faults, and drop faults if the pod is no longer a canary (e.g. after promotion). */
    @Scheduled(fixedDelay = 1000)
    public void enforceBounds() {
        Active a = active.get();
        if (a.mode() == FaultMode.NORMAL) return;
        if (a.expiresAt() != null && !clock.instant().isBefore(a.expiresAt())) {
            reset("system:expired");
        } else if (!injectionPermitted()) {
            reset("system:scope-exit");
        }
    }

    /** True if the current request should fail with HTTP 500 under HTTP_ERRORS. */
    public boolean shouldFailRequest() {
        return effectiveMode() == FaultMode.HTTP_ERRORS && ThreadLocalRandom.current().nextDouble() < props.errorRatio();
    }

    public Duration latency() { return props.latency(); }

    public List<FaultModeInfo> catalogue() {
        List<FaultModeInfo> list = new ArrayList<>();
        for (FaultMode m : FaultMode.values()) list.add(new FaultModeInfo(m, m.behaviour(), m.expectedMeasurement()));
        return list;
    }

    public record FaultModeInfo(FaultMode mode, String behaviour, String expectedMeasurement) {}
}
