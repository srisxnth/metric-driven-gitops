package io.releasecontrol.rollout;

/** Operator actions (report §3.1). Each is a request to the controller, never a direct state change. */
public enum RolloutAction {
    PROMOTE, PAUSE, RESUME, ABORT, RETRY;

    public static RolloutAction parse(String s) {
        return RolloutAction.valueOf(s.trim().toUpperCase());
    }
}
