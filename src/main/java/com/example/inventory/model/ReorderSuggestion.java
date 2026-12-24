package com.example.inventory.model;

/** Suggested replenishment for a product that is at or below its reorder point. */
public record ReorderSuggestion(
        long productId,
        String sku,
        String name,
        int quantityOnHand,
        int reorderPoint,
        int suggestedQuantity,
        int leadTimeDays,
        String reason) {}
