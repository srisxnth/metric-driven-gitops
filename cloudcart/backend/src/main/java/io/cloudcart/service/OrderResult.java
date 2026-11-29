package io.cloudcart.service;

import io.cloudcart.domain.OrderStatus;
import io.cloudcart.domain.PurchaseOrder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Explicit success/failure result returned for every order attempt (REQ-F02). */
public record OrderResult(Long orderId, OrderStatus status, BigDecimal total, String failureReason,
                          String customer, String servedByVersion, Instant createdAt, List<Line> lines) {

    public record Line(Long productId, String sku, String name, int quantity, BigDecimal unitPrice) {}

    public static OrderResult of(PurchaseOrder o) {
        return new OrderResult(o.getId(), o.getStatus(), o.getTotal(), o.getFailureReason(),
                o.getCustomer().getName(), o.getServedByVersion(), o.getCreatedAt(),
                o.getLines().stream().map(l -> new Line(l.getProduct().getId(), l.getProduct().getSku(),
                        l.getProduct().getName(), l.getQuantity(), l.getUnitPrice())).toList());
    }
}
