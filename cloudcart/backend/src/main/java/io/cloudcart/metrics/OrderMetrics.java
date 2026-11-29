package io.cloudcart.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

/**
 * Business-transaction telemetry used by the transaction-success gate (REQ-F06, REQ-Q03).
 * Exposed as cloudcart_orders_total{outcome="success|failure|rejected"; rejected (insufficient stock) is a business outcome excluded from the gate} on /actuator/prometheus.
 */
@Component
public class OrderMetrics {
    private final Counter success;
    private final Counter failure;
    private final Counter rejected;

    public OrderMetrics(MeterRegistry registry) {
        this.success = Counter.builder("cloudcart.orders").description("Order transactions by terminal outcome")
                .tag("outcome", "success").register(registry);
        this.failure = Counter.builder("cloudcart.orders").description("Order transactions by terminal outcome")
                .tag("outcome", "failure").register(registry);
        this.rejected = Counter.builder("cloudcart.orders").description("Order transactions by terminal outcome")
                .tag("outcome", "rejected").register(registry);
    }

    public void success() { success.increment(); }
    public void failure() { failure.increment(); }
    public void rejected() { rejected.increment(); }
}
