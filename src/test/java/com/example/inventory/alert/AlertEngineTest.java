package com.example.inventory.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.inventory.AppContext;
import com.example.inventory.model.Alert;
import com.example.inventory.model.AlertType;
import com.example.inventory.model.Product;
import com.example.inventory.util.Money;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AlertEngineTest {

    private AppContext app;

    @BeforeEach
    void setUp() {
        app = AppContext.inMemory();
    }

    @AfterEach
    void tearDown() {
        app.close();
    }

    @Test
    void raisesLowAndOutOfStockAlertsWithReorderSuggestions() {
        app.inventory().addProduct(product("LOW-1", 2, 5));
        app.inventory().addProduct(product("OUT-1", 0, 4));

        assertThat(app.alerts().listActive())
                .extracting(Alert::getType)
                .contains(AlertType.LOW_STOCK, AlertType.OUT_OF_STOCK);
        assertThat(app.alerts().reorderSuggestions()).hasSize(2);

        Alert first = app.alerts().listActive().get(0);
        app.alerts().acknowledge(first.getId());
        assertThat(app.alerts().listActive()).noneMatch(a -> a.getId() == first.getId());
    }

    @Test
    void alertsStayInSyncWhenQuantityChanges() {
        app.inventory().addProduct(product("LOW-3", 2, 5));
        Alert initial = app.alerts().listActive().get(0);
        assertThat(initial.getMessage()).contains("2 on hand");

        app.inventory().receive("LOW-3", 1, "MAIN", "PO", "PO-1", "tester");
        Alert updated =
                app.alerts().listActive().stream()
                        .filter(a -> a.getSku().equals("LOW-3"))
                        .findFirst()
                        .orElseThrow();
        assertThat(updated.getMessage()).contains("3 on hand");
        assertThat(updated.getSuggestedReorderQuantity())
                .isEqualTo(
                        app.alerts().suggestedQuantity(app.inventory().requireBySkuOrId("LOW-3")));

        app.inventory().receive("LOW-3", 10, "MAIN", "PO", "PO-2", "tester");
        assertThat(app.alerts().listActive()).noneMatch(a -> a.getSku().equals("LOW-3"));
    }

    @Test
    void snoozeHidesAlertUntilExpiry() {
        app.inventory().addProduct(product("LOW-2", 1, 5));
        Alert alert = app.alerts().listActive().get(0);
        app.alerts().snooze(alert.getId(), Duration.ofHours(2));
        assertThat(app.alerts().listActive()).isEmpty();
        assertThat(app.alerts().history()).isNotEmpty();
    }

    private static Product product(String sku, int qty, int reorder) {
        Product product = new Product();
        product.setSku(sku);
        product.setName(sku);
        product.setUnitPrice(Money.of("5.00"));
        product.setCostPrice(Money.of("2.00"));
        product.setQuantityOnHand(qty);
        product.setReorderPoint(reorder);
        product.setReorderQuantity(8);
        return product;
    }
}
