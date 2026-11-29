package io.releasecontrol.rollout;

import java.util.ArrayList;
import java.util.List;

/** Derives per-stage status from the step list and controller step index. */
public final class Stages {
    private Stages() {}

    /**
     * @param weights     setWeight values in step order (e.g. 10,25,50,75,100)
     * @param weightSteps step index of each setWeight within the full step list
     * @param currentStep status.currentStepIndex (== steps.length when complete)
     */
    public static List<StageView> derive(List<Integer> weights, List<Integer> weightSteps, int currentStep,
                                         boolean inProgress, RolloutPhase phase) {
        List<StageView> out = new ArrayList<>();
        boolean failed = phase == RolloutPhase.ABORTED || phase == RolloutPhase.DEGRADED;
        int activeIdx = -1;
        for (int i = 0; i < weights.size(); i++) {
            int stepIdx = weightSteps.get(i);
            int nextStep = i + 1 < weightSteps.size() ? weightSteps.get(i + 1) : Integer.MAX_VALUE;
            if (currentStep >= stepIdx && currentStep < nextStep) activeIdx = i;
        }
        for (int i = 0; i < weights.size(); i++) {
            StageView.Status st;
            if (!inProgress && !failed) {
                st = StageView.Status.PASSED; // no canary in flight: the last rollout completed every stage
            } else if (i < activeIdx) {
                st = StageView.Status.PASSED;
            } else if (i == activeIdx) {
                st = failed ? StageView.Status.FAILED : StageView.Status.ACTIVE;
            } else {
                st = StageView.Status.PENDING;
            }
            out.add(new StageView(i, weights.get(i), st));
        }
        return out;
    }
}
