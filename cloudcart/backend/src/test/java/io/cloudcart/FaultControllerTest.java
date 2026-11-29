package io.cloudcart;

import io.cloudcart.config.ReleaseIdentity;
import io.cloudcart.fault.*;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.*;

import static org.assertj.core.api.Assertions.*;

class FaultControllerTest {
    private static FaultLabProperties props(boolean enabled, FaultLabProperties.Scope scope, String labels, Duration max) {
        return new FaultLabProperties(enabled, scope, labels, FaultMode.NORMAL, max, Duration.ofMinutes(1),
                Duration.ofMillis(2500), 0.5, 1, 16);
    }

    private static final ReleaseIdentity ID = new ReleaseIdentity("v1.2.0", "a82fc31", "test");

    static final class MutableClock extends Clock {
        Instant now = Instant.parse("2026-11-28T10:00:00Z");
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    @Test
    @DisplayName("T-08: CPU and memory stress are released and NORMAL is restored on reset")
    void t08_resetRestoresNormalAfterStress() {
        FaultLabProperties p = props(true, FaultLabProperties.Scope.ALL, "/nonexistent", Duration.ofMinutes(10));
        StressWorkers stress = new StressWorkers(p);
        FaultController fc = new FaultController(p, ID, Clock.systemUTC(), stress, new SimpleMeterRegistry());

        fc.activate(FaultMode.MEMORY_STRESS, Duration.ofSeconds(30), "tester");
        assertThat(stress.allocatedMegabytes()).isEqualTo(16);
        fc.activate(FaultMode.CPU_STRESS, Duration.ofSeconds(30), "tester");
        assertThat(stress.cpuActive()).isTrue();
        assertThat(stress.allocatedMegabytes()).isZero();

        FaultState s = fc.reset("tester");
        assertThat(s.mode()).isEqualTo(FaultMode.NORMAL);
        assertThat(stress.cpuActive()).isFalse();
        assertThat(fc.effectiveMode()).isEqualTo(FaultMode.NORMAL);
    }

    @Test
    @DisplayName("T-23: faults are bounded by max duration and auto-reset when expired")
    void t23_faultsAutoExpire() {
        MutableClock clock = new MutableClock();
        FaultLabProperties p = props(true, FaultLabProperties.Scope.ALL, "/nonexistent", Duration.ofMinutes(2));
        FaultController fc = new FaultController(p, ID, clock, new StressWorkers(p), new SimpleMeterRegistry());

        FaultState s = fc.activate(FaultMode.HTTP_ERRORS, Duration.ofHours(5), "tester");
        assertThat(Duration.between(s.activatedAt(), s.expiresAt())).isEqualTo(Duration.ofMinutes(2));

        clock.now = clock.now.plus(Duration.ofMinutes(2));
        fc.enforceBounds();
        assertThat(fc.state().mode()).isEqualTo(FaultMode.NORMAL);
    }

    @Test
    @DisplayName("REQ-S03: a disabled lab rejects activation")
    void disabledLabRejects() {
        FaultLabProperties p = props(false, FaultLabProperties.Scope.ALL, "/nonexistent", Duration.ofMinutes(2));
        FaultController fc = new FaultController(p, ID, Clock.systemUTC(), new StressWorkers(p), new SimpleMeterRegistry());
        assertThatThrownBy(() -> fc.activate(FaultMode.HIGH_LATENCY, null, "tester"))
                .isInstanceOf(FaultLabDisabledException.class);
    }

    @Test
    @DisplayName("REQ-S03: CANARY_ONLY scope permits only canary pods and resets when the pod is promoted to stable")
    void canaryOnlyScope(@TempDir Path dir) throws Exception {
        Path labels = dir.resolve("labels");
        Files.writeString(labels, "app=\"cloudcart-backend\"\nrole=\"stable\"\n");
        FaultLabProperties p = props(true, FaultLabProperties.Scope.CANARY_ONLY, labels.toString(), Duration.ofMinutes(5));
        FaultController fc = new FaultController(p, ID, Clock.systemUTC(), new StressWorkers(p), new SimpleMeterRegistry());

        assertThatThrownBy(() -> fc.activate(FaultMode.HTTP_ERRORS, null, "tester"))
                .isInstanceOf(FaultLabDisabledException.class).hasMessageContaining("stable");

        Files.writeString(labels, "app=\"cloudcart-backend\"\nrole=\"canary\"\n");
        fc.activate(FaultMode.HTTP_ERRORS, null, "tester");
        assertThat(fc.effectiveMode()).isEqualTo(FaultMode.HTTP_ERRORS);

        // Argo Rollouts relabels the pod to stable after promotion: the fault must stop applying and reset.
        Files.writeString(labels, "app=\"cloudcart-backend\"\nrole=\"stable\"\n");
        assertThat(fc.effectiveMode()).isEqualTo(FaultMode.NORMAL);
        fc.enforceBounds();
        assertThat(fc.state().mode()).isEqualTo(FaultMode.NORMAL);
    }
}
