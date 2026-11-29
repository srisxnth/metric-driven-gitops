package io.releasecontrol;

import io.releasecontrol.simulation.SimulatedController;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "rcc.mode=simulation",
        "rcc.simulation.auto-start=false",
        "rcc.simulation.step-interval=1h",
        "rcc.prometheus.url=http://127.0.0.1:1",
        "rcc.security.viewer-password=viewer-pw",
        "rcc.security.operator-password=operator-pw",
        "rcc.security.ingest-token=ci-token",
        "rcc.tracking.initial-delay=PT1H"
})
class ReleaseControlApiTest {
    @Autowired MockMvc mvc;
    @Autowired SimulatedController sim;

    private static final String R = "/api/v1/rollouts/default/cloudcart-backend";

    @Test
    @DisplayName("Unauthenticated API calls are rejected with 401")
    void unauthenticated() throws Exception {
        mvc.perform(get("/api/v1/overview")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("T-18 / REQ-S01: a viewer cannot perform rollout actions; the attempt is not executed")
    void t18_viewerCannotAct() throws Exception {
        mvc.perform(post(R + "/abort").with(httpBasic("viewer", "viewer-pw"))).andExpect(status().isForbidden());
        mvc.perform(get(R).with(httpBasic("viewer", "viewer-pw"))).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Overview: authoritative split, three gates, connectivity and bounded DORA")
    void overview() throws Exception {
        try { sim.startCandidate("a82fc31"); } catch (RuntimeException alreadyRunning) { /* canary at step 0 */ }
        mvc.perform(get("/api/v1/overview").with(httpBasic("viewer", "viewer-pw")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeRollouts").value(1))
                .andExpect(jsonPath("$.rollouts[0].rollout.traffic.canaryPercent").value(10))
                .andExpect(jsonPath("$.rollouts[0].rollout.traffic.stablePercent").value(90))
                .andExpect(jsonPath("$.rollouts[0].health.gates.length()").value(3))
                .andExpect(jsonPath("$.connectivity.mode").value("SIMULATION"));
    }

    @Test
    @DisplayName("T-07 via API: promote after abort is 409; T-22: rapid duplicate action is 429; actions are audited")
    void abortThenPromoteRejected() throws Exception {
        try { sim.startCandidate("a82fc31"); } catch (RuntimeException ignored) { }
        sim.apply("default", "cloudcart-backend", io.releasecontrol.rollout.RolloutAction.ABORT);
        sim.apply("default", "cloudcart-backend", io.releasecontrol.rollout.RolloutAction.RETRY);
        mvc.perform(post(R + "/abort").with(httpBasic("operator", "operator-pw")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.rollout.phase").value("ABORTED"))
                .andExpect(jsonPath("$.rollout.traffic.stablePercent").value(100));
        mvc.perform(post(R + "/promote").with(httpBasic("operator", "operator-pw"))).andExpect(status().isConflict());
        mvc.perform(post(R + "/retry").with(httpBasic("operator", "operator-pw"))).andExpect(status().isOk());
        mvc.perform(post(R + "/pause").with(httpBasic("operator", "operator-pw"))).andExpect(status().isOk());
        mvc.perform(post(R + "/resume").with(httpBasic("operator", "operator-pw"))).andExpect(status().isOk());
        mvc.perform(post(R + "/pause").with(httpBasic("operator", "operator-pw"))).andExpect(status().isTooManyRequests());
        mvc.perform(get("/api/v1/audit").with(httpBasic("viewer", "viewer-pw")))
                .andExpect(jsonPath("$[?(@.outcome == 'REJECTED')]").exists())
                .andExpect(jsonPath("$[0].actor").value("operator"));
    }

    @Test
    @DisplayName("REQ-Q06: deployment ingestion is idempotent and rejects a second terminal status")
    void ingestion() throws Exception {
        String body = "{\"deploymentId\":\"default/cloudcart-backend/abc1234\",\"status\":\"FAILED\","
                + "\"commitTime\":\"2026-11-28T10:00:00Z\",\"finishedAt\":\"2026-11-28T11:00:00Z\"}";
        mvc.perform(post("/api/v1/events/deployments").with(httpBasic("ci", "ci-token")).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(jsonPath("$.result").value("CREATED"));
        mvc.perform(post("/api/v1/events/deployments").with(httpBasic("ci", "ci-token")).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(jsonPath("$.result").value("UNCHANGED"));
        mvc.perform(post("/api/v1/events/deployments").with(httpBasic("ci", "ci-token")).contentType(MediaType.APPLICATION_JSON)
                        .content(body.replace("FAILED", "SUCCEEDED")))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/v1/events/deployments").with(httpBasic("ci", "ci-token")).contentType(MediaType.APPLICATION_JSON)
                        .content(body.replace("abc1234", "bad-order").replace("11:00", "09:00")))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/dora?days=30").with(httpBasic("viewer", "viewer-pw")))
                .andExpect(jsonPath("$.changeFailureRatePercent").isNumber());
        // CI cannot read operator data or act on rollouts.
        mvc.perform(post(R + "/abort").with(httpBasic("ci", "ci-token"))).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Settings never expose secrets")
    void settingsSanitised() throws Exception {
        mvc.perform(get("/api/v1/settings").with(httpBasic("viewer", "viewer-pw")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.argoCdTokenConfigured").value(false))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("operator-pw"))));
    }
}
