package io.cloudcart.service;

import io.cloudcart.config.ReleaseIdentity;
import io.cloudcart.domain.*;
import io.cloudcart.domain.InsufficientStockException;
import io.cloudcart.fault.FaultController;
import io.cloudcart.fault.FaultMode;
import io.cloudcart.fault.InjectedFaultException;
import io.cloudcart.metrics.OrderMetrics;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.Map;
import java.util.TreeMap;

/**
 * Places orders atomically: inventory reservation and order creation commit together or not at all.
 * A failed attempt is recorded in its own transaction with status FAILED and inventory untouched (REQ-F02, T-10).
 */
@Service
public class OrderService {
    private final ProductRepository products;
    private final CustomerRepository customers;
    private final OrderRepository orders;
    private final FaultController faults;
    private final OrderMetrics metrics;
    private final ReleaseIdentity release;
    private final Clock clock;
    private final TransactionTemplate tx;

    public OrderService(ProductRepository products, CustomerRepository customers, OrderRepository orders,
                        FaultController faults, OrderMetrics metrics, ReleaseIdentity release, Clock clock,
                        PlatformTransactionManager txManager) {
        this.products = products;
        this.customers = customers;
        this.orders = orders;
        this.faults = faults;
        this.metrics = metrics;
        this.release = release;
        this.clock = clock;
        this.tx = new TransactionTemplate(txManager);
    }

    public OrderResult place(OrderRequest request) {
        Customer customer = customers.findById(request.customerId())
                .orElseThrow(() -> new NotFoundException("Customer " + request.customerId() + " not found"));
        try {
            PurchaseOrder saved = tx.execute(status -> {
                // Merge duplicate lines and lock products in a stable order to avoid deadlocks.
                Map<Long, Integer> qty = new TreeMap<>();
                request.lines().forEach(l -> qty.merge(l.productId(), l.quantity(), Integer::sum));
                BigDecimal total = BigDecimal.ZERO;
                java.util.List<java.util.Map.Entry<Product, Integer>> reserved = new java.util.ArrayList<>();
                for (var e : qty.entrySet()) {
                    Product p = products.findById(e.getKey())
                            .orElseThrow(() -> new NotFoundException("Product " + e.getKey() + " not found"));
                    p.reserve(e.getValue());
                    reserved.add(Map.entry(p, e.getValue()));
                    total = total.add(p.getPrice().multiply(BigDecimal.valueOf(e.getValue())));
                }
                if (faults.effectiveMode() == FaultMode.TRANSACTION_FAILURE) {
                    // Thrown inside the transaction: the reservations above are rolled back.
                    throw new InjectedFaultException("Injected transaction failure (fault lab: TRANSACTION_FAILURE)");
                }
                PurchaseOrder order = new PurchaseOrder(customer, OrderStatus.COMPLETED, total, null,
                        release.version(), clock.instant());
                reserved.forEach(r -> order.addLine(r.getKey(), r.getValue()));
                return orders.save(order);
            });
            metrics.success();
            return OrderResult.of(saved);
        } catch (NotFoundException e) {
            throw e;
        } catch (InsufficientStockException e) {
            // A business rejection, not a transaction failure: excluded from the transaction-success gate.
            metrics.rejected();
            throw e;
        } catch (RuntimeException e) {
            metrics.failure();
            PurchaseOrder failed = tx.execute(s -> orders.save(new PurchaseOrder(customer, OrderStatus.FAILED,
                    BigDecimal.ZERO, e.getMessage(), release.version(), clock.instant())));
            return OrderResult.of(failed);
        }
    }
}
