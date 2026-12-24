package com.example.inventory.model;

/** Raised when an issue would drive quantity below zero and backorders are disabled. */
public class InsufficientStockException extends DomainException {

    private final String sku;
    private final int requested;
    private final int available;

    public InsufficientStockException(String sku, int requested, int available) {
        super(
                "Insufficient stock for "
                        + sku
                        + ": requested "
                        + requested
                        + ", available "
                        + available);
        this.sku = sku;
        this.requested = requested;
        this.available = available;
    }

    public String getSku() {
        return sku;
    }

    public int getRequested() {
        return requested;
    }

    public int getAvailable() {
        return available;
    }
}
