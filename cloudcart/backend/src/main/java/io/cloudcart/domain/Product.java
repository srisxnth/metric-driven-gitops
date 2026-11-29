package io.cloudcart.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "product")
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String sku;

    @Column(nullable = false)
    private String name;

    private String category;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private int stock;

    @Column(name = "low_stock_threshold", nullable = false)
    private int lowStockThreshold;

    @Version
    private long version;

    protected Product() {}

    public Product(String sku, String name, String category, BigDecimal price, int stock, int lowStockThreshold) {
        this.sku = sku;
        this.name = name;
        this.category = category;
        this.price = price;
        this.stock = stock;
        this.lowStockThreshold = lowStockThreshold;
    }

    public void reserve(int quantity) {
        if (quantity <= 0) throw new IllegalArgumentException("quantity must be positive");
        if (stock < quantity) throw new InsufficientStockException(sku, stock, quantity);
        stock -= quantity;
    }

    public void restock(int quantity) {
        if (quantity <= 0) throw new IllegalArgumentException("quantity must be positive");
        stock += quantity;
    }

    public boolean isLowStock() { return stock <= lowStockThreshold; }

    public Long getId() { return id; }
    public String getSku() { return sku; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public BigDecimal getPrice() { return price; }
    public int getStock() { return stock; }
    public int getLowStockThreshold() { return lowStockThreshold; }
}
