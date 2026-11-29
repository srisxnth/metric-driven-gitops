package io.cloudcart.api;

import io.cloudcart.domain.OrderRepository;
import io.cloudcart.domain.OrderStatus;
import io.cloudcart.service.OrderRequest;
import io.cloudcart.service.OrderResult;
import io.cloudcart.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/v1/orders", "/api/orders"})
public class OrderController {
    private final OrderService service;
    private final OrderRepository orders;

    public OrderController(OrderService service, OrderRepository orders) {
        this.service = service;
        this.orders = orders;
    }

    /**
     * 201 for a committed order; 422 with status FAILED for a transaction that was rolled back.
     * Both bodies carry the explicit outcome so clients never infer success from a status code alone.
     */
    @PostMapping
    public ResponseEntity<OrderResult> place(@Valid @RequestBody OrderRequest request) {
        OrderResult r = service.place(request);
        return ResponseEntity.status(r.status() == OrderStatus.COMPLETED ? HttpStatus.CREATED : HttpStatus.UNPROCESSABLE_ENTITY)
                .body(r);
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<OrderResult> list(@RequestParam(defaultValue = "50") int limit) {
        int size = Math.max(1, Math.min(limit, 200));
        return orders.findAll(PageRequest.of(0, size, Sort.by(Sort.Direction.DESC, "createdAt")))
                .map(OrderResult::of).toList();
    }
}
