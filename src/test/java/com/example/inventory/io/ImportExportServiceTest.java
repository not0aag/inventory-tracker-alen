package com.example.inventory.io;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.inventory.AppContext;
import com.example.inventory.model.Product;
import com.example.inventory.util.Money;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ImportExportServiceTest {

    private AppContext app;

    @BeforeEach
    void setUp() {
        app = AppContext.inMemory();
        Product product = new Product();
        product.setSku("EXP-1");
        product.setName("Export item");
        product.setUnitPrice(Money.of("3.50"));
        product.setCostPrice(Money.of("1.25"));
        product.setQuantityOnHand(11);
        product.setReorderPoint(2);
        product.setReorderQuantity(5);
        app.inventory().addProduct(product);
        app.catalog().addSupplier("Vendor", "Ann", "ann@vendor.example", "555", 2);
    }

    @AfterEach
    void tearDown() {
        app.close();
    }

    @Test
    void csvAndJsonRoundTripProducts() {
        String csv = app.io().exportProductsCsv();
        String json = app.io().exportProductsJson();
        AppContext other = AppContext.inMemory();
        try {
            ImportResult csvResult = other.io().importProductsCsv(csv, false);
            assertThat(csvResult.hasErrors()).isFalse();
            assertThat(other.inventory().requireBySkuOrId("EXP-1").getQuantityOnHand())
                    .isEqualTo(11);

            AppContext jsonApp = AppContext.inMemory();
            try {
                ImportResult jsonResult = jsonApp.io().importProductsJson(json, false);
                assertThat(jsonResult.hasErrors()).isFalse();
                assertThat(jsonApp.inventory().requireBySkuOrId("EXP-1").getName())
                        .isEqualTo("Export item");
            } finally {
                jsonApp.close();
            }
        } finally {
            other.close();
        }
    }

    @Test
    void invalidRowsAreReportedWithRowNumbersAndDryRunDoesNotWrite() {
        String csv =
                """
                sku,name,unitPrice,costPrice,quantityOnHand,reorderPoint,reorderQuantity
                BAD SKU,Nope,1,1,1,1,1
                GOOD-1,Good,1.00,0.50,4,1,2
                """;
        ImportResult dry = app.io().importProductsCsv(csv, true);
        assertThat(dry.dryRun()).isTrue();
        assertThat(dry.errors()).extracting(ImportResult.RowError::rowNumber).contains(2);
        assertThat(app.store().products().findBySku("GOOD-1")).isEmpty();

        ImportResult live = app.io().importProductsCsv(csv, false);
        assertThat(live.errors()).isNotEmpty();
        assertThat(app.store().products().findBySku("GOOD-1")).isPresent();
    }

    @Test
    void movementCsvImportAppliesReceiveAndIssue() {
        String csv =
                """
                sku,type,quantity,quantityAfter,location,reason,reference,actor,timestamp
                EXP-1,ISSUE,2,9,MAIN,Sale,SO-1,tester,2026-01-01T00:00:00Z
                EXP-1,RECEIVE,1,10,MAIN,PO,PO-1,tester,2026-01-01T00:00:00Z
                """;
        ImportResult result = app.io().importMovementsCsv(csv, false);
        assertThat(result.hasErrors()).isFalse();
        assertThat(app.inventory().requireBySkuOrId("EXP-1").getQuantityOnHand()).isEqualTo(10);
        assertThat(app.io().exportMovementsCsv()).contains("EXP-1");
        assertThat(app.io().exportMovementsJson()).contains("EXP-1");
        assertThat(app.io().exportCategoriesJson()).isNotNull();
        ImportResult bad = app.io().importProductsJson("{", false);
        assertThat(bad.hasErrors()).isTrue();
    }

    @Test
    void supplierExportImportRoundTrip() {
        String csv = app.io().exportSuppliersCsv();
        AppContext other = AppContext.inMemory();
        try {
            ImportResult result = other.io().importSuppliersCsv(csv, false);
            assertThat(result.hasErrors()).isFalse();
            assertThat(other.catalog().requireSupplierByName("Vendor").getLeadTimeDays())
                    .isEqualTo(2);
        } finally {
            other.close();
        }
    }
}
