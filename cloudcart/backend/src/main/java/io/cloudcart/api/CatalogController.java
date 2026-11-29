package io.cloudcart.api;

import io.cloudcart.domain.*;
import io.cloudcart.service.DashboardService;
import io.cloudcart.service.NotFoundException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Read APIs for the store. Paths are versioned (/api/v1); the unversioned /api/products and /api/customers
 * paths named in the report (Appendix E) are kept as aliases.
 */
@RestController
public class CatalogController {
    private final ProductRepository products;
    private final CustomerRepository customers;
    private final DashboardService dashboard;

    public CatalogController(ProductRepository products, CustomerRepository customers, DashboardService dashboard) {
        this.products = products;
        this.customers = customers;
        this.dashboard = dashboard;
    }

    public record ProductView(Long id, String sku, String name, String category, java.math.BigDecimal price,
                              int stock, int lowStockThreshold, boolean lowStock) {
        static ProductView of(Product p) {
            return new ProductView(p.getId(), p.getSku(), p.getName(), p.getCategory(), p.getPrice(), p.getStock(),
                    p.getLowStockThreshold(), p.isLowStock());
        }
    }

    @GetMapping({"/api/v1/products", "/api/products"})
    public List<ProductView> products() {
        return products.findAll().stream().map(ProductView::of).toList();
    }

    @GetMapping({"/api/v1/products/{id}", "/api/products/{id}"})
    public ProductView product(@PathVariable Long id) {
        return products.findById(id).map(ProductView::of).orElseThrow(() -> new NotFoundException("Product " + id + " not found"));
    }

    @GetMapping({"/api/v1/inventory", "/api/inventory"})
    public List<ProductView> inventory() {
        return products.findAll().stream().map(ProductView::of)
                .sorted((a, b) -> Integer.compare(a.stock(), b.stock())).toList();
    }

    public record RestockRequest(int quantity) {}

    @PostMapping("/api/v1/inventory/{id}/restock")
    @Transactional
    public ProductView restock(@PathVariable Long id, @RequestBody RestockRequest req) {
        Product p = products.findById(id).orElseThrow(() -> new NotFoundException("Product " + id + " not found"));
        p.restock(req.quantity());
        return ProductView.of(p);
    }

    @GetMapping({"/api/v1/customers", "/api/customers"})
    public List<Customer> customers() { return customers.findAll(); }

    @GetMapping("/api/v1/dashboard")
    public DashboardService.Summary dashboard() { return dashboard.summary(); }
}
