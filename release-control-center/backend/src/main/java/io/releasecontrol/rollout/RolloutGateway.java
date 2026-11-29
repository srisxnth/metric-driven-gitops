package io.releasecontrol.rollout;

import java.util.List;
import java.util.Optional;

/** Port to the progressive-delivery controller (Argo Rollouts). Scoped to reads plus approved actions (REQ-I03). */
public interface RolloutGateway {
    List<RolloutView> list();

    Optional<RolloutView> get(String namespace, String name);

    /** Sends the action to the controller. Callers must re-read state afterwards (report §4.4). */
    void apply(String namespace, String name, RolloutAction action);

    String kind();

    boolean reachable();

    /** Pod-template hash whose telemetry represents this rollout's candidate. */
    default String metricsHash(RolloutView v) {
        return v.candidateHash() != null ? v.candidateHash() : v.stableHash();
    }
}
