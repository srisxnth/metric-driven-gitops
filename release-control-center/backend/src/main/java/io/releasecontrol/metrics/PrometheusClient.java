package io.releasecontrol.metrics;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.releasecontrol.analysis.MetricReading;
import io.releasecontrol.config.RccProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;

/**
 * Prometheus HTTP API adapter (REQ-I02) with an explicit timeout and explicit no-data behaviour:
 * timeouts, errors and empty vectors all yield a null value, which the gate evaluator treats as INCONCLUSIVE.
 */
@Component
public class PrometheusClient implements MetricsGateway {
    private static final Logger log = LoggerFactory.getLogger(PrometheusClient.class);
    private final HttpClient http;
    private final ObjectMapper json;
    private final RccProperties.Prometheus cfg;
    private final Clock clock;

    public PrometheusClient(RccProperties props, ObjectMapper json, Clock clock) {
        this.cfg = props.prometheus();
        this.json = json;
        this.clock = clock;
        this.http = HttpClient.newBuilder().connectTimeout(cfg.timeout()).build();
    }

    @Override
    public MetricReading query(String promql, String window) {
        try {
            String url = cfg.url() + "/api/v1/query?query=" + URLEncoder.encode(promql, StandardCharsets.UTF_8);
            HttpResponse<String> resp = http.send(HttpRequest.newBuilder(URI.create(url)).timeout(cfg.timeout()).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) return MetricReading.noData(promql, window, clock.instant());
            JsonNode result = json.readTree(resp.body()).path("data").path("result");
            if (!result.isArray() || result.isEmpty()) return MetricReading.noData(promql, window, clock.instant());
            String raw = result.get(0).path("value").get(1).asText();
            double v = switch (raw) {
                case "NaN" -> Double.NaN;
                case "+Inf" -> Double.POSITIVE_INFINITY;
                case "-Inf" -> Double.NEGATIVE_INFINITY;
                default -> Double.parseDouble(raw);
            };
            return new MetricReading(v, null, promql, window, clock.instant());
        } catch (Exception e) {
            log.debug("Prometheus query failed: {}", e.getMessage());
            return MetricReading.noData(promql, window, clock.instant());
        }
    }

    @Override
    public boolean reachable() {
        try {
            HttpResponse<String> r = http.send(HttpRequest.newBuilder(URI.create(cfg.url() + "/-/ready"))
                    .timeout(Duration.ofSeconds(3)).GET().build(), HttpResponse.BodyHandlers.ofString());
            return r.statusCode() == 200;
        } catch (Exception e) {
            return false;
        }
    }
}
