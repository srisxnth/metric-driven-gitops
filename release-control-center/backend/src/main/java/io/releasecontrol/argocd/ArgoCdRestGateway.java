package io.releasecontrol.argocd;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.releasecontrol.config.RccProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Argo CD REST adapter (GET /api/v1/applications) using a read-only project token held server-side. */
public class ArgoCdRestGateway implements GitOpsGateway {
    private static final Logger log = LoggerFactory.getLogger(ArgoCdRestGateway.class);
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final ObjectMapper json;
    private final RccProperties.ArgoCd cfg;

    public ArgoCdRestGateway(RccProperties props, ObjectMapper json) {
        this.cfg = props.argocd();
        this.json = json;
    }

    @Override
    public String kind() { return "argocd"; }

    @Override
    public boolean reachable() {
        try {
            return fetch().statusCode() == 200;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public List<ApplicationView> applications() {
        List<ApplicationView> out = new ArrayList<>();
        try {
            HttpResponse<String> resp = fetch();
            if (resp.statusCode() != 200) {
                log.warn("Argo CD returned {}", resp.statusCode());
                return out;
            }
            for (JsonNode item : json.readTree(resp.body()).path("items")) {
                JsonNode spec = item.path("spec");
                JsonNode src = spec.path("source");
                JsonNode st = item.path("status");
                out.add(new ApplicationView(
                        item.path("metadata").path("name").asText(),
                        spec.path("project").asText(null),
                        src.path("repoURL").asText(null),
                        src.path("path").asText(null),
                        src.path("targetRevision").asText(null),
                        st.path("sync").path("revision").asText(null),
                        st.path("sync").path("status").asText("Unknown"),
                        st.path("health").path("status").asText("Unknown"),
                        parse(st.path("reconciledAt").asText(null))));
            }
        } catch (Exception e) {
            log.warn("Argo CD unreachable: {}", e.getMessage());
        }
        return out;
    }

    private HttpResponse<String> fetch() throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(cfg.url() + "/api/v1/applications"))
                .timeout(Duration.ofSeconds(5)).GET();
        if (cfg.token() != null && !cfg.token().isBlank()) b.header("Authorization", "Bearer " + cfg.token());
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static Instant parse(String s) {
        try { return s == null ? null : Instant.parse(s); } catch (RuntimeException e) { return null; }
    }
}
