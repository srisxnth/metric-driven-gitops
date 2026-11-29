package io.cloudcart;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.cloudcart.fault.FaultController;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability
@ActiveProfiles("test")
class CloudCartApiIntegrationTest {
    private static final String TOKEN = "test-operator-token";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired FaultController faults;

    @AfterEach
    void reset() { faults.reset("test"); }

    private int stockOf(long productId) throws Exception {
        String body = mvc.perform(get("/api/v1/products/" + productId)).andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("stock").asInt();
    }

    private static String order(long productId, int qty) {
        return "{\"customerId\":1,\"lines\":[{\"productId\":" + productId + ",\"quantity\":" + qty + "}]}";
    }

    @Test
    @DisplayName("REQ-F01: product, customer and dashboard reads return valid data (versioned and alias paths)")
    void readsWork() throws Exception {
        mvc.perform(get("/api/v1/products")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(5));
        mvc.perform(get("/api/products")).andExpect(status().isOk());
        mvc.perform(get("/api/customers")).andExpect(status().isOk()).andExpect(jsonPath("$[0].email").exists());
        mvc.perform(get("/api/v1/dashboard")).andExpect(status().isOk())
                .andExpect(jsonPath("$.productCount").value(5))
                .andExpect(jsonPath("$.weeklyRevenue.length()").value(7));
    }

    @Test
    @DisplayName("T-10: a valid order commits and decrements inventory exactly once")
    void t10_validOrderDecrementsInventory() throws Exception {
        int before = stockOf(2);
        mvc.perform(post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON).content(order(2, 3)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.total").value(2997.00));
        assertThat(stockOf(2)).isEqualTo(before - 3);
    }

    @Test
    @DisplayName("REQ-F02: an injected transaction failure returns FAILED and leaves inventory unchanged")
    void transactionFailureKeepsInventoryConsistent() throws Exception {
        int before = stockOf(3);
        activate("TRANSACTION_FAILURE");
        mvc.perform(post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON).content(order(3, 2)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.failureReason").value(org.hamcrest.Matchers.containsString("Injected")));
        assertThat(stockOf(3)).isEqualTo(before);
    }

    @Test
    @DisplayName("Insufficient stock is a 409 business rejection, not a transaction failure")
    void insufficientStock() throws Exception {
        mvc.perform(post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON).content(order(5, 100)))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":1,\"lines\":[{\"productId\":5,\"quantity\":100},{\"productId\":5,\"quantity\":100},{\"productId\":5,\"quantity\":100},{\"productId\":5,\"quantity\":100}]}"))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("T-19 / REQ-S01: fault activation without a valid operator token is rejected")
    void t19_unauthorisedFaultRejected() throws Exception {
        mvc.perform(put("/api/v1/faults").contentType(MediaType.APPLICATION_JSON).content("{\"mode\":\"HTTP_ERRORS\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/v1/faults").header("X-Operator-Token", "wrong")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"mode\":\"HTTP_ERRORS\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/faults")).andExpect(jsonPath("$.mode").value("NORMAL"));
    }

    @Test
    @DisplayName("T-11: HTTP_ERRORS fails roughly half of business requests; reset restores NORMAL")
    void t11_httpErrorsAndReset() throws Exception {
        activate("HTTP_ERRORS");
        int errors = 0;
        for (int i = 0; i < 200; i++) {
            int s = mvc.perform(get("/api/v1/products")).andReturn().getResponse().getStatus();
            if (s == 500) errors++;
        }
        assertThat(errors).isBetween(60, 140);
        // The fault API itself is never affected, so an operator can always reset.
        mvc.perform(post("/api/v1/faults/reset").header("X-Operator-Token", TOKEN)).andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("NORMAL"));
        mvc.perform(get("/api/v1/products")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("REQ-Q05: Prometheus endpoint exposes latency histogram, order outcomes and release labels")
    void prometheusEndpoint() throws Exception {
        mvc.perform(get("/api/v1/products"));
        mvc.perform(post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON).content(order(1, 1)));
        String body = mvc.perform(get("/actuator/prometheus")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(body).contains("http_server_requests_seconds_bucket");
        assertThat(body).contains("cloudcart_orders_total");
        assertThat(body).contains("outcome=\"success\"");
        assertThat(body).contains("version=\"v1.2.0\"");
        assertThat(body).contains("cloudcart_fault_active");
    }

    @Test
    @DisplayName("Release identity endpoint reports version and fault mode")
    void releaseEndpoint() throws Exception {
        JsonNode n = json.readTree(mvc.perform(get("/api/v1/release")).andReturn().getResponse().getContentAsString());
        assertThat(n.get("application").asText()).isEqualTo("cloudcart-backend");
        assertThat(n.get("faultMode").asText()).isEqualTo("NORMAL");
    }

    private void activate(String mode) throws Exception {
        mvc.perform(put("/api/v1/faults").header("X-Operator-Token", TOKEN).header("X-Operator-Id", "it-test")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"mode\":\"" + mode + "\",\"durationSeconds\":60}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.mode").value(mode));
    }
}
