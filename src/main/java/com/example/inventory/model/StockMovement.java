package com.example.inventory.model;

import java.time.Instant;
import java.util.Objects;

/** Immutable audit record of a stock change. */
public final class StockMovement {

    private long id;
    private long productId;
    private String sku;
    private MovementType type;
    private int quantity;
    private int quantityAfter;
    private String location;
    private String fromLocation;
    private String toLocation;
    private String reason;
    private String reference;
    private String actor;
    private Instant timestamp;

    public StockMovement() {}

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public long getProductId() {
        return productId;
    }

    public void setProductId(long productId) {
        this.productId = productId;
    }

    public String getSku() {
        return sku;
    }

    public void setSku(String sku) {
        this.sku = sku;
    }

    public MovementType getType() {
        return type;
    }

    public void setType(MovementType type) {
        this.type = type;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public int getQuantityAfter() {
        return quantityAfter;
    }

    public void setQuantityAfter(int quantityAfter) {
        this.quantityAfter = quantityAfter;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getFromLocation() {
        return fromLocation;
    }

    public void setFromLocation(String fromLocation) {
        this.fromLocation = fromLocation;
    }

    public String getToLocation() {
        return toLocation;
    }

    public void setToLocation(String toLocation) {
        this.toLocation = toLocation;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getReference() {
        return reference;
    }

    public void setReference(String reference) {
        this.reference = reference;
    }

    public String getActor() {
        return actor;
    }

    public void setActor(String actor) {
        this.actor = actor;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }

    public StockMovement copy() {
        StockMovement copy = new StockMovement();
        copy.id = id;
        copy.productId = productId;
        copy.sku = sku;
        copy.type = type;
        copy.quantity = quantity;
        copy.quantityAfter = quantityAfter;
        copy.location = location;
        copy.fromLocation = fromLocation;
        copy.toLocation = toLocation;
        copy.reason = reason;
        copy.reference = reference;
        copy.actor = actor;
        copy.timestamp = timestamp;
        return copy;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof StockMovement that)) {
            return false;
        }
        return id == that.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
