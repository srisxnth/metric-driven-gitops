package io.cloudcart.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public interface OrderRepository extends JpaRepository<PurchaseOrder, Long> {
    List<PurchaseOrder> findTop10ByOrderByCreatedAtDesc();

    List<PurchaseOrder> findByCreatedAtAfterOrderByCreatedAtAsc(Instant after);

    long countByStatus(OrderStatus status);

    @Query("select coalesce(sum(o.total), 0) from PurchaseOrder o where o.status = io.cloudcart.domain.OrderStatus.COMPLETED")
    BigDecimal completedRevenue();
}
