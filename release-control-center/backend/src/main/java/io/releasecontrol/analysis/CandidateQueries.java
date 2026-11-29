package io.releasecontrol.analysis;

/**
 * Candidate-specific PromQL (report §2.5, §7.6, R-04). Every query filters on the Argo Rollouts pod-template
 * hash so stable traffic can never mask a candidate failure. Mirrors argo-rollouts/analysis-template.yaml.
 */
public final class CandidateQueries {
    private CandidateQueries() {}

    private static String sel(String namespace, String hash, String extra) {
        return "{namespace=\"" + namespace + "\",rollouts_pod_template_hash=\"" + hash + "\""
                + ",uri=~\"/api/.*\",uri!~\"/api/v1/(faults|release).*\"" + extra + "}";
    }

    public static String httpSuccessRatio(String ns, String hash, String w) {
        return "sum(rate(http_server_requests_seconds_count" + sel(ns, hash, ",status!~\"5..\"") + "[" + w + "]))"
                + " / sum(rate(http_server_requests_seconds_count" + sel(ns, hash, "") + "[" + w + "]))";
    }

    public static String requestSamples(String ns, String hash, String w) {
        return "sum(increase(http_server_requests_seconds_count" + sel(ns, hash, "") + "[" + w + "]))";
    }

    public static String p95Seconds(String ns, String hash, String w) {
        return "histogram_quantile(0.95, sum by (le) (rate(http_server_requests_seconds_bucket" + sel(ns, hash, "") + "[" + w + "])))";
    }

    private static String orders(String ns, String hash, String outcome) {
        return "cloudcart_orders_total{namespace=\"" + ns + "\",rollouts_pod_template_hash=\"" + hash + "\",outcome=~\"" + outcome + "\"}";
    }

    public static String transactionSuccessRatio(String ns, String hash, String w) {
        return "sum(rate(" + orders(ns, hash, "success") + "[" + w + "])) / sum(rate(" + orders(ns, hash, "success|failure") + "[" + w + "]))";
    }

    public static String transactionSamples(String ns, String hash, String w) {
        return "sum(increase(" + orders(ns, hash, "success|failure") + "[" + w + "]))";
    }
}
