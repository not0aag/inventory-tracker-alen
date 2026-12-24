package com.example.inventory.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Catalog item with pricing, reorder policy, and per-location stock.
 *
 * <p>The original {@code InventoryTracker} semantics live on this type: {@link
 * #checkStockLevel(int)} is true when quantity on hand is at least the threshold, matching {@code
 * stockLevel >= threshold}.
 */
public final class Product {

    private long id;
    private String sku;
    private String name;
    private String description;
    private Long categoryId;
    private Long supplierId;
    private BigDecimal unitPrice = BigDecimal.ZERO;
    private BigDecimal costPrice = BigDecimal.ZERO;
    private int quantityOnHand;
    private int reorderPoint;
    private int reorderQuantity;
    private Integer maxStock;
    private String unitOfMeasure = "ea";
    private String barcode;
    private String location = "MAIN";
    private Map<String, Integer> stockByLocation = new LinkedHashMap<>();
    private boolean active = true;
    private long version;
    private Instant createdAt;
    private Instant updatedAt;

    public Product() {}

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getSku() {
        return sku;
    }

    public void setSku(String sku) {
        this.sku = sku;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
    }

    public Long getSupplierId() {
        return supplierId;
    }

    public void setSupplierId(Long supplierId) {
        this.supplierId = supplierId;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }

    public BigDecimal getCostPrice() {
        return costPrice;
    }

    public void setCostPrice(BigDecimal costPrice) {
        this.costPrice = costPrice;
    }

    public int getQuantityOnHand() {
        return quantityOnHand;
    }

    public void setQuantityOnHand(int quantityOnHand) {
        this.quantityOnHand = quantityOnHand;
    }

    public int getReorderPoint() {
        return reorderPoint;
    }

    public void setReorderPoint(int reorderPoint) {
        this.reorderPoint = reorderPoint;
    }

    public int getReorderQuantity() {
        return reorderQuantity;
    }

    public void setReorderQuantity(int reorderQuantity) {
        this.reorderQuantity = reorderQuantity;
    }

    public Integer getMaxStock() {
        return maxStock;
    }

    public void setMaxStock(Integer maxStock) {
        this.maxStock = maxStock;
    }

    public String getUnitOfMeasure() {
        return unitOfMeasure;
    }

    public void setUnitOfMeasure(String unitOfMeasure) {
        this.unitOfMeasure = unitOfMeasure;
    }

    public String getBarcode() {
        return barcode;
    }

    public void setBarcode(String barcode) {
        this.barcode = barcode;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public Map<String, Integer> getStockByLocation() {
        return stockByLocation;
    }

    public void setStockByLocation(Map<String, Integer> stockByLocation) {
        this.stockByLocation =
                stockByLocation == null
                        ? new LinkedHashMap<>()
                        : new LinkedHashMap<>(stockByLocation);
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public long getVersion() {
        return version;
    }

    public void setVersion(long version) {
        this.version = version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    /**
     * Original {@code InventoryTracker.checkStockLevel} behavior: true when stock is greater than
     * or equal to the threshold.
     */
    public boolean checkStockLevel(int threshold) {
        return quantityOnHand >= threshold;
    }

    /** True when quantity is strictly below the given threshold, matching {@code alertLowStock}. */
    public boolean isBelowThreshold(int threshold) {
        return quantityOnHand < threshold;
    }

    public boolean isLowStock() {
        return quantityOnHand > 0 && quantityOnHand <= reorderPoint;
    }

    public boolean isOutOfStock() {
        return quantityOnHand == 0;
    }

    public boolean isOverstock() {
        return maxStock != null && quantityOnHand > maxStock;
    }

    public StockStatus stockStatus() {
        if (quantityOnHand <= 0) {
            return StockStatus.OUT;
        }
        if (quantityOnHand <= reorderPoint) {
            return StockStatus.LOW;
        }
        return StockStatus.HEALTHY;
    }

    public int quantityAt(String locationCode) {
        if (locationCode == null || locationCode.isBlank()) {
            return quantityOnHand;
        }
        return stockByLocation.getOrDefault(locationCode, 0);
    }

    public void recalculateQuantity() {
        int total = 0;
        for (int qty : stockByLocation.values()) {
            total += qty;
        }
        this.quantityOnHand = total;
        if (location == null || location.isBlank() || !stockByLocation.containsKey(location)) {
            this.location = stockByLocation.keySet().stream().findFirst().orElse("MAIN");
        }
    }

    public Product copy() {
        Product copy = new Product();
        copy.id = id;
        copy.sku = sku;
        copy.name = name;
        copy.description = description;
        copy.categoryId = categoryId;
        copy.supplierId = supplierId;
        copy.unitPrice = unitPrice;
        copy.costPrice = costPrice;
        copy.quantityOnHand = quantityOnHand;
        copy.reorderPoint = reorderPoint;
        copy.reorderQuantity = reorderQuantity;
        copy.maxStock = maxStock;
        copy.unitOfMeasure = unitOfMeasure;
        copy.barcode = barcode;
        copy.location = location;
        copy.stockByLocation = new LinkedHashMap<>(stockByLocation);
        copy.active = active;
        copy.version = version;
        copy.createdAt = createdAt;
        copy.updatedAt = updatedAt;
        return copy;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Product product)) {
            return false;
        }
        return id == product.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "Product{id=" + id + ", sku='" + sku + "', qty=" + quantityOnHand + "}";
    }
}
