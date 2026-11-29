package io.releasecontrol.rollout;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Normalised, read-only view of one Argo Rollouts object, as confirmed by the controller (REQ-F05).
 *
 * @param stableHash      pod-template hash serving stable traffic (status.stableRS)
 * @param candidateHash   pod-template hash of the desired revision (status.currentPodHash)
 * @param currentStep     status.currentStepIndex
 * @param annotations     release identity annotations on the pod template (commit sha/time, version)
 */
public record RolloutView(
        String namespace,
        String name,
        RolloutPhase phase,
        String message,
        String stableImage,
        String candidateImage,
        String stableHash,
        String candidateHash,
        int currentStep,
        int totalSteps,
        List<StageView> stages,
        TrafficSplit traffic,
        String revision,
        AnalysisRunView analysis,
        List<RolloutEventView> events,
        Map<String, String> annotations,
        Instant observedAt) {

    /** A canary is in flight when the desired revision differs from the stable one. */
    public boolean canaryInProgress() {
        return candidateHash != null && stableHash != null && !candidateHash.equals(stableHash);
    }

    public String annotation(String key) {
        return annotations == null ? null : annotations.get(key);
    }
}
