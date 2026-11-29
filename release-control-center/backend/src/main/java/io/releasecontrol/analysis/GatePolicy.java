package io.releasecontrol.analysis;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Gate thresholds (report Table 3.2). Defaults match the report: HTTP success >= 98%, P95 <= 500 ms,
 * transaction success >= 97%. Kept identical to argo-rollouts/analysis-template.yaml.
 */
@ConfigurationProperties(prefix = "rcc.gates")
public record GatePolicy(Double httpSuccessMinPercent, Double p95MaxMillis, Double transactionSuccessMinPercent,
                         Long minRequestSamples, Long minTransactionSamples, String window, Integer failureLimit) {
    public GatePolicy {
        httpSuccessMinPercent = httpSuccessMinPercent == null ? 98.0 : httpSuccessMinPercent;
        p95MaxMillis = p95MaxMillis == null ? 500.0 : p95MaxMillis;
        transactionSuccessMinPercent = transactionSuccessMinPercent == null ? 97.0 : transactionSuccessMinPercent;
        minRequestSamples = minRequestSamples == null ? 30L : minRequestSamples;
        minTransactionSamples = minTransactionSamples == null ? 10L : minTransactionSamples;
        window = window == null ? "2m" : window;
        failureLimit = failureLimit == null ? 1 : failureLimit;
    }

    public List<GateDefinition> gates() {
        return List.of(
                GateDefinition.httpSuccess(httpSuccessMinPercent, minRequestSamples),
                GateDefinition.p95Latency(p95MaxMillis, minRequestSamples),
                GateDefinition.transactionSuccess(transactionSuccessMinPercent, minTransactionSamples));
    }
}
