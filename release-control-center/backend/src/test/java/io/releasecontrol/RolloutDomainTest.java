package io.releasecontrol;

import io.releasecontrol.rollout.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

class RolloutDomainTest {
    @Test
    @DisplayName("T-06: a 50% weight yields a 50/50 split from one authoritative value")
    void t06_split() {
        TrafficSplit s = TrafficSplit.fromCanaryWeight(50, "controller");
        assertThat(s.stablePercent()).isEqualTo(50);
        assertThat(s.canaryPercent()).isEqualTo(50);
        assertThat(TrafficSplit.fromCanaryWeight(10, "c").stablePercent()).isEqualTo(90);
        assertThatThrownBy(() -> new TrafficSplit(90, 50, "x")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("T-07: promotion after abort is rejected; retry is the only path forward")
    void t07_noPromoteAfterAbort() {
        assertThatThrownBy(() -> RolloutStateMachine.check(RolloutPhase.ABORTED, true, RolloutAction.PROMOTE))
                .isInstanceOf(ActionRejectedException.class).hasMessageContaining("retried");
        assertThat(RolloutStateMachine.allowed(RolloutPhase.ABORTED, true)).containsExactly(RolloutAction.RETRY);
        assertThatCode(() -> RolloutStateMachine.check(RolloutPhase.PAUSED, true, RolloutAction.PROMOTE)).doesNotThrowAnyException();
        assertThat(RolloutStateMachine.allowed(RolloutPhase.HEALTHY, false)).isEmpty();
    }

    @Test
    @DisplayName("REQ-F05: stages 10/25/50/75/100 report passed/active/pending from the controller step index")
    void stages() {
        List<Integer> w = List.of(10, 25, 50, 75, 100);
        List<Integer> idx = List.of(0, 2, 4, 6, 8);
        List<StageView> at50 = Stages.derive(w, idx, 5, true, RolloutPhase.PAUSED);
        assertThat(at50).extracting(StageView::status).containsExactly(
                StageView.Status.PASSED, StageView.Status.PASSED, StageView.Status.ACTIVE,
                StageView.Status.PENDING, StageView.Status.PENDING);
        List<StageView> aborted = Stages.derive(w, idx, 2, true, RolloutPhase.ABORTED);
        assertThat(aborted.get(1).status()).isEqualTo(StageView.Status.FAILED);
        assertThat(Stages.derive(w, idx, 9, false, RolloutPhase.HEALTHY)).allMatch(s -> s.status() == StageView.Status.PASSED);
    }
}
