package io.releasecontrol.rollout;

public class ActionRejectedException extends RuntimeException {
    public ActionRejectedException(String message) { super(message); }
}
