package io.releasecontrol.rollout;

/** One canary stage (10/25/50/75/100) with its controller-confirmed status. */
public record StageView(int index, int weight, Status status) {
    public enum Status { PASSED, ACTIVE, PENDING, FAILED }
}
