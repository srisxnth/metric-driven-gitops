package io.releasecontrol;

import io.releasecontrol.dora.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

class DoraCalculatorTest {
    static final Instant FROM = Instant.parse("2026-11-21T00:00:00Z");
    static final Instant TO = Instant.parse("2026-11-28T00:00:00Z");

    static DeploymentEvent ev(String id, Instant finished, DeploymentStatus s, Duration lead) {
        return new DeploymentEvent(id, "cloudcart-backend", "default", "v", "sha", "img",
                lead == null ? null : finished.minus(lead), null, finished, s, "test");
    }

    @Test
    @DisplayName("T-05: duplicate failure events with the same id count once")
    void t05_duplicatesCountOnce() {
        Instant t = FROM.plus(Duration.ofDays(1));
        List<DeploymentEvent> events = List.of(
                ev("d1", t, DeploymentStatus.FAILED, null),
                ev("d1", t, DeploymentStatus.FAILED, null),
                ev("d1", t, DeploymentStatus.FAILED, null),
                ev("d2", t, DeploymentStatus.SUCCEEDED, Duration.ofHours(1)));
        DoraReport r = DoraCalculator.compute(events, List.of(), FROM, TO);
        assertThat(r.deployments()).isEqualTo(2);
        assertThat(r.failedDeployments()).isEqualTo(1);
        assertThat(r.changeFailureRatePercent()).isEqualTo(50.0);
    }

    @Test
    @DisplayName("REQ-Q06 regression for report §7.8: CFR can never exceed 100% (the 650% defect)")
    void cfrBounded() {
        Instant t = FROM.plus(Duration.ofHours(5));
        List<DeploymentEvent> events = new ArrayList<>();
        for (int i = 0; i < 13; i++) events.add(ev("only-failure", t, DeploymentStatus.FAILED, null)); // 13 repeated measurements
        events.add(ev("only-failure", t, DeploymentStatus.SUCCEEDED, null)); // conflicting duplicate: FAILED wins
        DoraReport r = DoraCalculator.compute(events, List.of(), FROM, TO);
        assertThat(r.changeFailureRatePercent()).isBetween(0.0, 100.0).isEqualTo(100.0);
    }

    @Test
    @DisplayName("Zero denominator yields null (no data), never 0% or NaN")
    void emptyWindow() {
        DoraReport r = DoraCalculator.compute(List.of(), List.of(), FROM, TO);
        assertThat(r.changeFailureRatePercent()).isNull();
        assertThat(r.leadTimeMedianHours()).isNull();
        assertThat(r.meanTimeToRecoveryMinutes()).isNull();
        assertThat(r.deploymentFrequencyPerDay()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("§7.4 definitions: frequency per day, median lead time, MTTR mean; window is half-open")
    void definitions() {
        List<DeploymentEvent> events = new ArrayList<>();
        for (int i = 0; i < 14; i++) {
            events.add(ev("ok" + i, FROM.plus(Duration.ofHours(12L * i + 1)), DeploymentStatus.SUCCEEDED, Duration.ofHours(1 + (i % 3))));
        }
        events.add(ev("bad", FROM.plus(Duration.ofDays(3)), DeploymentStatus.FAILED, Duration.ofHours(1)));
        events.add(ev("outside", TO, DeploymentStatus.SUCCEEDED, Duration.ofHours(1))); // excluded: [from, to)
        List<RecoveryEvent> rec = List.of(new RecoveryEvent("bad", FROM.plus(Duration.ofDays(3)),
                FROM.plus(Duration.ofDays(3)).plus(Duration.ofMinutes(12).plusSeconds(24)), "gate"));
        DoraReport r = DoraCalculator.compute(events, rec, FROM, TO);
        assertThat(r.deployments()).isEqualTo(15);
        assertThat(r.deploymentFrequencyPerDay()).isEqualTo(2.0);
        assertThat(r.leadTimeMedianHours()).isEqualTo(2.0);
        assertThat(r.changeFailureRatePercent()).isEqualTo(6.67);
        assertThat(r.meanTimeToRecoveryMinutes()).isEqualTo(12.4);
        assertThat(r.classification().deploymentFrequency()).isEqualTo("Elite");
        assertThat(r.definitions()).hasSize(5);
    }

    @Test
    void invalidWindowRejected() {
        assertThatThrownBy(() -> DoraCalculator.compute(List.of(), List.of(), TO, FROM)).isInstanceOf(IllegalArgumentException.class);
    }
}
