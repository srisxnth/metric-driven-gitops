package io.releasecontrol.rollout;

import java.util.EnumSet;
import java.util.Set;

/**
 * Which operator actions are legal in which phase. Prevents conflicting manual and controller actions
 * (report §3.8) and, in particular, promotion after an abort (T-07).
 */
public final class RolloutStateMachine {
    private RolloutStateMachine() {}

    public static Set<RolloutAction> allowed(RolloutPhase phase, boolean canaryInProgress) {
        return switch (phase) {
            case PROGRESSING -> EnumSet.of(RolloutAction.PAUSE, RolloutAction.ABORT, RolloutAction.PROMOTE);
            case PAUSED -> EnumSet.of(RolloutAction.RESUME, RolloutAction.PROMOTE, RolloutAction.ABORT);
            case ABORTED, DEGRADED -> EnumSet.of(RolloutAction.RETRY);
            case HEALTHY -> canaryInProgress ? EnumSet.of(RolloutAction.ABORT) : EnumSet.noneOf(RolloutAction.class);
            case UNKNOWN -> EnumSet.noneOf(RolloutAction.class);
        };
    }

    public static void check(RolloutPhase phase, boolean canaryInProgress, RolloutAction action) {
        if (!allowed(phase, canaryInProgress).contains(action)) {
            throw new ActionRejectedException(action + " is not permitted while the rollout is " + phase
                    + (phase == RolloutPhase.ABORTED && action == RolloutAction.PROMOTE
                    ? ": an aborted candidate must be retried (re-analysed) before it can be promoted" : ""));
        }
    }
}
