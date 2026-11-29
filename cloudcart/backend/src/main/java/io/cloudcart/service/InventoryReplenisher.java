package io.cloudcart.service;

import io.cloudcart.domain.Product;
import io.cloudcart.domain.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Simulated supplier for long-running load experiments: tops up stock that falls to its low-stock threshold
 * so sustained k6 traffic measures release health rather than an emptied catalogue.
 */
@Component
@ConditionalOnProperty(prefix = "cloudcart.inventory", name = "auto-replenish", havingValue = "true")
public class InventoryReplenisher {
    private static final Logger log = LoggerFactory.getLogger(InventoryReplenisher.class);
    private final ProductRepository products;

    public InventoryReplenisher(ProductRepository products) {
        this.products = products;
    }

    @Scheduled(fixedDelayString = "${cloudcart.inventory.replenish-interval:PT30S}")
    @Transactional
    public void replenish() {
        for (Product p : products.findAll()) {
            if (p.isLowStock()) {
                int amount = Math.max(50, p.getLowStockThreshold() * 10);
                p.restock(amount);
                log.info("Replenished sku={} by {}", p.getSku(), amount);
            }
        }
    }
}
