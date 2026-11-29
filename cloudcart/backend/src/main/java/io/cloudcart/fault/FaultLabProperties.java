package io.cloudcart.fault;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Safety envelope for the fault lab (REQ-S03, T-23). Every limit is bounded so a fault cannot run away.
 *
 * @param enabled           master switch; disabled by default so production-like environments are safe
 * @param scope             ALL = any pod may inject; CANARY_ONLY = only pods labelled role=canary by Argo Rollouts
 * @param podLabelsFile     Downward API file with this pod's labels (used for CANARY_ONLY)
 * @param startupMode       optional fault to arm on boot (used by the automated faulty-candidate experiment)
 * @param maxDuration       hard ceiling on any fault duration; faults auto-reset to NORMAL afterwards
 * @param defaultDuration   duration used when a request does not specify one
 * @param latency           injected delay for HIGH_LATENCY
 * @param errorRatio        share of requests failed with HTTP 500 for HTTP_ERRORS
 * @param cpuThreads        worker threads used for CPU_STRESS
 * @param memoryMegabytes   heap allocated for MEMORY_STRESS
 */
@ConfigurationProperties(prefix = "cloudcart.fault-lab")
public record FaultLabProperties(
        boolean enabled,
        Scope scope,
        String podLabelsFile,
        FaultMode startupMode,
        Duration maxDuration,
        Duration defaultDuration,
        Duration latency,
        double errorRatio,
        int cpuThreads,
        int memoryMegabytes) {

    public enum Scope { ALL, CANARY_ONLY }

    public FaultLabProperties {
        scope = scope == null ? Scope.CANARY_ONLY : scope;
        podLabelsFile = podLabelsFile == null ? "/etc/podinfo/labels" : podLabelsFile;
        startupMode = startupMode == null ? FaultMode.NORMAL : startupMode;
        maxDuration = maxDuration == null ? Duration.ofMinutes(15) : maxDuration;
        defaultDuration = defaultDuration == null ? Duration.ofMinutes(5) : defaultDuration;
        latency = latency == null ? Duration.ofMillis(2500) : latency;
        if (errorRatio <= 0 || errorRatio > 1) errorRatio = 0.5;
        cpuThreads = Math.max(1, Math.min(cpuThreads <= 0 ? 2 : cpuThreads, 4));
        memoryMegabytes = Math.max(16, Math.min(memoryMegabytes <= 0 ? 128 : memoryMegabytes, 256));
    }
}
