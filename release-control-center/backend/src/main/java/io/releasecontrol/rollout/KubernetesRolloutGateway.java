package io.releasecontrol.rollout;

import io.fabric8.kubernetes.api.model.GenericKubernetesResource;
import io.fabric8.kubernetes.api.model.apps.ReplicaSet;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.dsl.base.PatchContext;
import io.fabric8.kubernetes.client.dsl.base.PatchType;
import io.fabric8.kubernetes.client.dsl.base.ResourceDefinitionContext;
import io.releasecontrol.config.RccProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.*;

/**
 * Argo Rollouts adapter over the Kubernetes API. Actions use the same patches as the
 * {@code kubectl argo rollouts} plugin, so the controller remains the single decision maker.
 * RBAC for this service account is limited to get/list/watch plus patch on rollouts (REQ-I03, §4.7).
 */
public class KubernetesRolloutGateway implements RolloutGateway {
    private static final Logger log = LoggerFactory.getLogger(KubernetesRolloutGateway.class);

    static final ResourceDefinitionContext ROLLOUT = new ResourceDefinitionContext.Builder()
            .withGroup("argoproj.io").withVersion("v1alpha1").withKind("Rollout").withPlural("rollouts").withNamespaced(true).build();
    static final ResourceDefinitionContext ANALYSIS_RUN = new ResourceDefinitionContext.Builder()
            .withGroup("argoproj.io").withVersion("v1alpha1").withKind("AnalysisRun").withPlural("analysisruns").withNamespaced(true).build();

    private final KubernetesClient client;
    private final List<String> namespaces;

    public KubernetesRolloutGateway(KubernetesClient client, RccProperties props) {
        this.client = client;
        this.namespaces = props.kubernetes().namespaces();
    }

    @Override
    public String kind() { return "kubernetes"; }

    @Override
    public boolean reachable() {
        try {
            client.genericKubernetesResources(ROLLOUT).inNamespace(namespaces.get(0)).list();
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    @Override
    public List<RolloutView> list() {
        List<RolloutView> out = new ArrayList<>();
        for (String ns : namespaces) {
            try {
                for (GenericKubernetesResource r : client.genericKubernetesResources(ROLLOUT).inNamespace(ns).list().getItems()) {
                    out.add(toView(r));
                }
            } catch (RuntimeException e) {
                log.warn("Cannot list rollouts in {}: {}", ns, e.getMessage());
            }
        }
        return out;
    }

    @Override
    public Optional<RolloutView> get(String namespace, String name) {
        GenericKubernetesResource r = client.genericKubernetesResources(ROLLOUT).inNamespace(namespace).withName(name).get();
        return Optional.ofNullable(r).map(this::toView);
    }

    @Override
    public void apply(String namespace, String name, RolloutAction action) {
        var res = client.genericKubernetesResources(ROLLOUT).inNamespace(namespace).withName(name);
        PatchContext merge = PatchContext.of(PatchType.JSON_MERGE);
        switch (action) {
            case PAUSE -> res.patch(merge, "{\"spec\":{\"paused\":true}}");
            case RESUME -> res.patch(merge, "{\"spec\":{\"paused\":false}}");
            case ABORT -> res.subresource("status").patch(merge, "{\"status\":{\"abort\":true}}");
            case RETRY -> res.subresource("status").patch(merge, "{\"status\":{\"abort\":false}}");
            case PROMOTE -> {
                res.patch(merge, "{\"spec\":{\"paused\":false}}");
                res.subresource("status").patch(merge, "{\"status\":{\"pauseConditions\":null}}");
            }
        }
    }

    // ---- mapping -------------------------------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    RolloutView toView(GenericKubernetesResource r) {
        String ns = r.getMetadata().getNamespace();
        String name = r.getMetadata().getName();
        Map<String, Object> spec = map(r.getAdditionalProperties().get("spec"));
        Map<String, Object> status = map(r.getAdditionalProperties().get("status"));

        boolean aborted = Boolean.TRUE.equals(status.get("abort"));
        RolloutPhase phase = RolloutPhase.parse(str(status.get("phase")), aborted);
        String stableHash = str(status.get("stableRS"));
        String candidateHash = str(status.get("currentPodHash"));
        int currentStep = status.get("currentStepIndex") instanceof Number n ? n.intValue() : 0;

        Map<String, Object> template = map(spec.get("template"));
        Map<String, Object> podSpec = map(template.get("spec"));
        List<Object> containers = podSpec.get("containers") instanceof List<?> l ? (List<Object>) l : List.of();
        String candidateImage = containers.isEmpty() ? null : str(map(containers.get(0)).get("image"));
        Map<String, String> annotations = new HashMap<>();
        map(map(template.get("metadata")).get("annotations")).forEach((k, v) -> annotations.put(k, str(v)));

        List<Object> steps = (List<Object>) map(map(spec.get("strategy")).get("canary")).getOrDefault("steps", List.of());
        List<Integer> weights = new ArrayList<>();
        List<Integer> weightSteps = new ArrayList<>();
        for (int i = 0; i < steps.size(); i++) {
            Object w = map(steps.get(i)).get("setWeight");
            if (w instanceof Number n) {
                weights.add(n.intValue());
                weightSteps.add(i);
            }
        }
        boolean inProgress = candidateHash != null && stableHash != null && !candidateHash.equals(stableHash);

        // Authoritative weight: status.canary.weights (traffic router) when present, else derived from the step.
        int canaryWeight = 0;
        String source = "controller:status.canary.weights";
        Map<String, Object> weightsStatus = map(map(status.get("canary")).get("weights"));
        Object cw = map(weightsStatus.get("canary")).get("weight");
        if (cw instanceof Number n) {
            canaryWeight = n.intValue();
        } else if (inProgress) {
            source = "controller:currentStepIndex";
            for (int i = 0; i < weightSteps.size(); i++) if (weightSteps.get(i) <= currentStep) canaryWeight = weights.get(i);
        }
        if (!inProgress && !aborted) canaryWeight = 0;

        String stableImage = stableImage(ns, stableHash).orElse(inProgress ? null : candidateImage);
        String analysisName = str(map(map(status.get("canary")).get("currentBackgroundAnalysisRunStatus")).get("name"));
        AnalysisRunView analysis = analysisName == null ? null : analysisRun(ns, analysisName);

        return new RolloutView(ns, name, phase, str(status.get("message")), stableImage, candidateImage,
                stableHash, candidateHash, currentStep, steps.size(),
                Stages.derive(weights, weightSteps, currentStep, inProgress, phase),
                TrafficSplit.fromCanaryWeight(canaryWeight, source),
                str(map(r.getMetadata().getAnnotations() == null ? Map.of() : r.getMetadata().getAnnotations())
                        .get("rollout.argoproj.io/revision")),
                analysis, List.of(), annotations, Instant.now());
    }

    private Optional<String> stableImage(String ns, String hash) {
        if (hash == null) return Optional.empty();
        try {
            return client.apps().replicaSets().inNamespace(ns).withLabel("rollouts-pod-template-hash", hash).list().getItems()
                    .stream().findFirst().map(ReplicaSet::getSpec)
                    .map(s -> s.getTemplate().getSpec().getContainers().get(0).getImage());
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    @SuppressWarnings("unchecked")
    private AnalysisRunView analysisRun(String ns, String name) {
        try {
            GenericKubernetesResource ar = client.genericKubernetesResources(ANALYSIS_RUN).inNamespace(ns).withName(name).get();
            if (ar == null) return null;
            Map<String, Object> st = map(ar.getAdditionalProperties().get("status"));
            List<AnalysisRunView.Measurement> ms = new ArrayList<>();
            for (Object mr : st.get("metricResults") instanceof List<?> l ? (List<Object>) l : List.of()) {
                Map<String, Object> m = map(mr);
                List<Object> meas = m.get("measurements") instanceof List<?> l2 ? (List<Object>) l2 : List.of();
                if (!meas.isEmpty()) {
                    Map<String, Object> last = map(meas.get(meas.size() - 1));
                    ms.add(new AnalysisRunView.Measurement(str(m.get("name")), str(last.get("phase")), str(last.get("value")),
                            parse(str(last.get("finishedAt")))));
                }
            }
            return new AnalysisRunView(name, str(st.get("phase")), parse(str(st.get("startedAt"))), str(st.get("message")), ms);
        } catch (RuntimeException e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object o) {
        return o instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
    }

    private static String str(Object o) { return o == null ? null : o.toString(); }

    private static Instant parse(String s) {
        try { return s == null ? null : Instant.parse(s); } catch (RuntimeException e) { return null; }
    }
}
