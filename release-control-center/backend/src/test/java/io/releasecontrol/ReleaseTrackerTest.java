package io.releasecontrol;

import io.releasecontrol.dora.DoraReport;
import io.releasecontrol.dora.DoraService;
import io.releasecontrol.rollout.RolloutAction;
import io.releasecontrol.simulation.SimulatedController;
import io.releasecontrol.simulation.SyntheticTelemetry;
import io.releasecontrol.tracking.ReleaseTracker;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * T-14 / T-15 / T-16 against the simulated controller: a healthy candidate completes 100% and records a
 * successful deployment; a faulty candidate auto-aborts without manual action, restores stable traffic and
 * records a failed deployment with a closed recovery.
 */
@SpringBootTest
@DirtiesContext
@TestPropertySource(properties = {
        "rcc.mode=simulation",
        "rcc.simulation.auto-start=false",
        "rcc.simulation.step-interval=0s",
        "rcc.simulation.tick=PT1H",
        "rcc.tracking.initial-delay=PT1H",
        "rcc.prometheus.url=http://127.0.0.1:1"
})
class ReleaseTrackerTest {
    @Autowired SimulatedController sim;
    @Autowired SyntheticTelemetry telemetry;
    @Autowired ReleaseTracker tracker;
    @Autowired DoraService dora;

    @Test
    @DisplayName("T-14 + T-15 + T-16: healthy promotion, automatic abort and recovery are recorded once each")
    void lifecycle() {
        tracker.poll();
        telemetry.setFault(SyntheticTelemetry.Fault.NORMAL);
        sim.startCandidate("v1.3.0");
        for (int i = 0; i < 10; i++) { sim.tick(); tracker.poll(); }
        var healthy = sim.list().get(0);
        assertThat(healthy.phase().name()).isEqualTo("HEALTHY");
        assertThat(healthy.stableImage()).endsWith(":v1.3.0");

        telemetry.setFault(SyntheticTelemetry.Fault.HTTP_ERRORS);
        sim.startCandidate("v1.4.0-faulty");
        for (int i = 0; i < 5; i++) { sim.tick(); tracker.poll(); }
        var aborted = sim.list().get(0);
        assertThat(aborted.phase().name()).isEqualTo("ABORTED");
        assertThat(aborted.traffic().stablePercent()).isEqualTo(100);
        assertThat(aborted.stableImage()).endsWith(":v1.3.0");
        assertThat(aborted.message()).contains("Metric gate failed");

        DoraReport r = dora.report(1);
        assertThat(r.deployments()).isEqualTo(2);
        assertThat(r.successfulDeployments()).isEqualTo(1);
        assertThat(r.failedDeployments()).isEqualTo(1);
        assertThat(r.changeFailureRatePercent()).isEqualTo(50.0);
        assertThat(r.recoveries()).isEqualTo(1);
        assertThat(dora.openRecoveries()).isEmpty();

        sim.apply("default", "cloudcart-backend", RolloutAction.RETRY);
        telemetry.setFault(SyntheticTelemetry.Fault.NORMAL);
    }
}
