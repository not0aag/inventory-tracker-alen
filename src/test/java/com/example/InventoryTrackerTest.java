package com.example;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import org.junit.jupiter.api.Test;

class InventoryTrackerTest {

    @Test
    void checkStockLevelIsTrueWhenStockIsAtLeastThreshold() {
        InventoryTracker tracker = new InventoryTracker(10);
        assertThat(tracker.checkStockLevel(10)).isTrue();
        assertThat(tracker.checkStockLevel(9)).isTrue();
        assertThat(tracker.checkStockLevel(11)).isFalse();
    }

    @Test
    void alertLowStockPrintsWhenStockIsBelowThreshold() {
        InventoryTracker tracker = new InventoryTracker(3);
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PrintStream original = System.out;
        System.setOut(new PrintStream(buffer));
        try {
            tracker.alertLowStock(5);
        } finally {
            System.setOut(original);
        }
        assertThat(buffer.toString()).contains("Alert: Stock level is low! Current: 3");
        assertThat(tracker.isLowStock(5)).isTrue();
        assertThat(tracker.lowStockMessage(5)).isEqualTo("Alert: Stock level is low! Current: 3");
    }

    @Test
    void alertLowStockIsSilentWhenStockMeetsThreshold() {
        InventoryTracker tracker = new InventoryTracker(5);
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PrintStream original = System.out;
        System.setOut(new PrintStream(buffer));
        try {
            tracker.alertLowStock(5);
        } finally {
            System.setOut(original);
        }
        assertThat(buffer.toString()).isEmpty();
        assertThat(tracker.isLowStock(5)).isFalse();
        tracker.setStockLevel(8);
        assertThat(tracker.getStockLevel()).isEqualTo(8);
    }
}
