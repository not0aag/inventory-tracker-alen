package com.example.inventory.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ProductTest {

    @Test
    void checkStockLevelMatchesOriginalTrackerSemantics() {
        Product product = new Product();
        product.setQuantityOnHand(7);
        product.setReorderPoint(5);
        assertThat(product.checkStockLevel(7)).isTrue();
        assertThat(product.checkStockLevel(8)).isFalse();
        assertThat(product.isBelowThreshold(8)).isTrue();
        assertThat(product.isLowStock()).isFalse();
        product.setQuantityOnHand(5);
        assertThat(product.isLowStock()).isTrue();
        product.setQuantityOnHand(0);
        assertThat(product.isOutOfStock()).isTrue();
        assertThat(product.stockStatus()).isEqualTo(StockStatus.OUT);
    }

    @Test
    void locationBalancesRollUpToQuantityOnHand() {
        Product product = new Product();
        product.getStockByLocation().put("MAIN", 4);
        product.getStockByLocation().put("EAST", 6);
        product.recalculateQuantity();
        assertThat(product.getQuantityOnHand()).isEqualTo(10);
        assertThat(product.quantityAt("EAST")).isEqualTo(6);
        product.setMaxStock(8);
        assertThat(product.isOverstock()).isTrue();
    }
}
