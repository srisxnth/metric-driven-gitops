package io.cloudcart.service;

import io.cloudcart.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.*;
import java.time.format.TextStyle;
import java.util.*;

@Service
public class DashboardService {
    private final ProductRepository products;
    private final OrderRepository orders;
    private final CustomerRepository customers;
    private final Clock clock;

    public DashboardService(ProductRepository products, OrderRepository orders, CustomerRepository customers, Clock clock) {
        this.products = products;
        this.orders = orders;
        this.customers = customers;
        this.clock = clock;
    }

    public record DayRevenue(String day, LocalDate date, BigDecimal revenue) {}

    public record Summary(BigDecimal totalRevenue, long orderCount, long completedOrders, long failedOrders,
                          long productCount, long customerCount, long lowStockCount,
                          List<DayRevenue> weeklyRevenue, List<OrderResult> recentOrders) {}

    @Transactional(readOnly = true)
    public Summary summary() {
        List<Product> all = products.findAll();
        LocalDate today = LocalDate.now(clock.withZone(ZoneOffset.UTC));
        Map<LocalDate, BigDecimal> perDay = new LinkedHashMap<>();
        for (int i = 6; i >= 0; i--) perDay.put(today.minusDays(i), BigDecimal.ZERO);
        Instant since = today.minusDays(6).atStartOfDay().toInstant(ZoneOffset.UTC);
        for (PurchaseOrder o : orders.findByCreatedAtAfterOrderByCreatedAtAsc(since)) {
            if (o.getStatus() != OrderStatus.COMPLETED) continue;
            LocalDate d = LocalDate.ofInstant(o.getCreatedAt(), ZoneOffset.UTC);
            perDay.computeIfPresent(d, (k, v) -> v.add(o.getTotal()));
        }
        List<DayRevenue> weekly = perDay.entrySet().stream()
                .map(e -> new DayRevenue(e.getKey().getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
                        e.getKey(), e.getValue()))
                .toList();
        return new Summary(
                orders.completedRevenue(),
                orders.count(),
                orders.countByStatus(OrderStatus.COMPLETED),
                orders.countByStatus(OrderStatus.FAILED),
                all.size(),
                customers.count(),
                all.stream().filter(Product::isLowStock).count(),
                weekly,
                orders.findTop10ByOrderByCreatedAtDesc().stream().map(OrderResult::of).toList());
    }
}
