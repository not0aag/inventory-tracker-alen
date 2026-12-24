package com.example;

/**
 * Original inventory tracker retained from the {@code development} branch.
 *
 * <p>{@link #checkStockLevel(int)} is true when {@code stockLevel >= threshold}. {@link
 * #alertLowStock(int)} reports when {@code stockLevel < threshold}. StockPilot re-expresses the
 * same rules on {@code Product} and {@code InventoryService}.
 */
public class InventoryTracker {
    private int stockLevel;

    public InventoryTracker(int initialStock) {
        this.stockLevel = initialStock;
    }

    public int getStockLevel() {
        return stockLevel;
    }

    public void setStockLevel(int stockLevel) {
        this.stockLevel = stockLevel;
    }

    // New method added
    public boolean checkStockLevel(int threshold) {
        return stockLevel >= threshold;
    }

    // Second new method added
    public void alertLowStock(int threshold) {
        if (stockLevel < threshold) {
            System.out.println("Alert: Stock level is low! Current: " + stockLevel);
        }
    }

    /**
     * Same condition as {@link #alertLowStock(int)}, without writing to stdout. Useful for tests
     * and for mapping onto StockPilot alerts.
     */
    public boolean isLowStock(int threshold) {
        return stockLevel < threshold;
    }

    /**
     * Message produced by the original low-stock alert, or {@code null} when stock is sufficient.
     */
    public String lowStockMessage(int threshold) {
        if (isLowStock(threshold)) {
            return "Alert: Stock level is low! Current: " + stockLevel;
        }
        return null;
    }
}
