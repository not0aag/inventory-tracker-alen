package com.example.inventory.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.inventory.AppContext;
import com.example.inventory.model.InsufficientStockException;
import com.example.inventory.model.MovementType;
import com.example.inventory.model.Product;
import com.example.inventory.model.ProductQuery;
import com.example.inventory.model.ValidationException;
import com.example.inventory.util.Money;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class InventoryServiceTest {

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
    void receiveIssueAdjustAndTransferWriteMovements() {
        Product product = sample("SKU-1", 10);
        app.inventory().addProduct(product);

        app.inventory().receive("SKU-1", 5, "MAIN", "PO", "PO-1", "tester");
        app.inventory().issue("SKU-1", 3, "MAIN", "Sale", "SO-1", "tester");
        app.inventory().adjust("SKU-1", 20, "MAIN", "Count", "tester");
        app.inventory().transfer("SKU-1", 4, "MAIN", "EAST", "Move", "tester");

        Product loaded = app.inventory().requireBySkuOrId("SKU-1");
        assertThat(loaded.getQuantityOnHand()).isEqualTo(20);
        assertThat(loaded.quantityAt("EAST")).isEqualTo(4);
        assertThat(app.inventory().movementsFor("SKU-1"))
                .extracting(m -> m.getType())
                .contains(
                        MovementType.RECEIVE,
                        MovementType.ISSUE,
                        MovementType.ADJUST,
                        MovementType.TRANSFER);
    }

    @Test
    void issueRejectsNegativeStockUnlessBackordersEnabled() {
        app.inventory().addProduct(sample("SKU-2", 2));
        assertThatThrownBy(() -> app.inventory().issue("SKU-2", 5, "MAIN", "Sale", null, "tester"))
                .isInstanceOf(InsufficientStockException.class);
        app.config().setBackordersEnabled(true);
        Product issued = app.inventory().issue("SKU-2", 5, "MAIN", "Sale", null, "tester");
        assertThat(issued.getQuantityOnHand()).isEqualTo(-3);
    }

    @Test
    void originalThresholdAndLowStockAlertArePreserved() {
        app.inventory().addProduct(sample("SKU-3", 4));
        assertThat(app.inventory().checkStockLevel("SKU-3", 4)).isTrue();
        assertThat(app.inventory().checkStockLevel("SKU-3", 5)).isFalse();
        assertThat(app.inventory().alertLowStock("SKU-3", 5))
                .isEqualTo("Alert: Stock level is low! Current: 4");
        assertThat(app.inventory().alertLowStock("SKU-3", 4)).isNull();
    }

    @Test
    void duplicateSkuAndInactiveIssueAreRejected() {
        app.inventory().addProduct(sample("SKU-4", 1));
        assertThatThrownBy(() -> app.inventory().addProduct(sample("sku-4", 1)))
                .isInstanceOf(ValidationException.class);
        Product product = app.inventory().requireBySkuOrId("SKU-4");
        app.inventory().deactivate(product.getId());
        assertThatThrownBy(() -> app.inventory().issue("SKU-4", 1, "MAIN", "Sale", null, "tester"))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void searchFiltersAndPaginates() {
        app.inventory().addProduct(sample("AAA-1", 1));
        app.inventory().addProduct(sample("BBB-1", 9));
        ProductQuery query = new ProductQuery().setSearch("aaa").setLimit(10);
        assertThat(app.inventory().search(query).items()).hasSize(1);
        assertThat(app.inventory().search(new ProductQuery().setLimit(1).setOffset(0)).total())
                .isEqualTo(2);
        assertThat(
                        app.inventory()
                                .search(
                                        new ProductQuery()
                                                .setStatus(
                                                        com.example.inventory.model.StockStatus.LOW)
                                                .setSortField(ProductQuery.SortField.QUANTITY)
                                                .setAscending(false)
                                                .setLocation("MAIN"))
                                .items())
                .isNotEmpty();
        app.inventory().returnStock("AAA-1", 2, "MAIN", "Customer return", "RMA-1", "tester");
        assertThat(app.inventory().requireBySkuOrId("AAA-1").getQuantityOnHand()).isEqualTo(3);
        assertThat(app.inventory().allMovements()).isNotEmpty();
        assertThat(app.inventory().isAboveThreshold(app.inventory().requireBySkuOrId("BBB-1"), 9))
                .isTrue();
    }

    private static Product sample(String sku, int qty) {
        Product product = new Product();
        product.setSku(sku);
        product.setName("Sample " + sku);
        product.setUnitPrice(Money.of("9.99"));
        product.setCostPrice(Money.of("4.00"));
        product.setQuantityOnHand(qty);
        product.setReorderPoint(3);
        product.setReorderQuantity(6);
        product.setLocation("MAIN");
        return product;
    }
}
