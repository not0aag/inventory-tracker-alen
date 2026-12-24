package com.example.inventory.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.inventory.model.Alert;
import com.example.inventory.model.AlertSeverity;
import com.example.inventory.model.AlertType;
import com.example.inventory.model.Category;
import com.example.inventory.model.MovementType;
import com.example.inventory.model.Product;
import com.example.inventory.model.StockMovement;
import com.example.inventory.model.Supplier;
import com.example.inventory.repository.json.JsonInventoryStore;
import com.example.inventory.repository.memory.InMemoryInventoryStore;
import com.example.inventory.repository.sqlite.SqliteInventoryStore;
import com.example.inventory.util.Money;
import java.nio.file.Path;
import java.time.Instant;
import java.util.stream.Stream;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class RepositoryContractTest {

    @TempDir Path tempDir;

    static Stream<Arguments> backends() {
        return Stream.of(Arguments.of("memory"), Arguments.of("json"), Arguments.of("sqlite"));
    }

    @ParameterizedTest
    @MethodSource("backends")
    void storesRoundTripCatalogStockAndAlerts(String backend) {
        Path dir = tempDir.resolve(backend);
        try (InventoryStore store = open(backend, dir)) {
            Instant now = Instant.parse("2026-01-01T00:00:00Z");
            Category category = new Category();
            category.setName("Tools");
            category.setCreatedAt(now);
            category.setUpdatedAt(now);
            category = store.categories().save(category);

            Supplier supplier = new Supplier();
            supplier.setName("Acme");
            supplier.setLeadTimeDays(4);
            supplier.setActive(true);
            supplier.setCreatedAt(now);
            supplier.setUpdatedAt(now);
            supplier = store.suppliers().save(supplier);

            Product product = new Product();
            product.setSku("TOOL-1");
            product.setName("Hammer");
            product.setCategoryId(category.getId());
            product.setSupplierId(supplier.getId());
            product.setUnitPrice(Money.of("12.00"));
            product.setCostPrice(Money.of("5.00"));
            product.setQuantityOnHand(7);
            product.setReorderPoint(2);
            product.setReorderQuantity(4);
            product.setUnitOfMeasure("ea");
            product.setLocation("MAIN");
            product.getStockByLocation().put("MAIN", 7);
            product.setActive(true);
            product.setCreatedAt(now);
            product.setUpdatedAt(now);
            product = store.products().save(product);

            StockMovement movement = new StockMovement();
            movement.setProductId(product.getId());
            movement.setSku(product.getSku());
            movement.setType(MovementType.RECEIVE);
            movement.setQuantity(7);
            movement.setQuantityAfter(7);
            movement.setTimestamp(now);
            store.movements().save(movement);

            Alert alert = new Alert();
            alert.setType(AlertType.LOW_STOCK);
            alert.setSeverity(AlertSeverity.WARNING);
            alert.setProductId(product.getId());
            alert.setSku(product.getSku());
            alert.setMessage("low");
            alert.setCreatedAt(now);
            store.alerts().save(alert);

            assertThat(store.products().findById(product.getId())).isPresent();
            assertThat(store.categories().findById(category.getId())).isPresent();
            assertThat(store.suppliers().findById(supplier.getId())).isPresent();
            assertThat(store.movements().findById(1)).isPresent();
            assertThat(store.movements().findByProductId(product.getId())).hasSize(1);
            assertThat(store.movements().findByType(MovementType.RECEIVE)).hasSize(1);
            assertThat(
                            store.alerts()
                                    .findOpenByProductAndType(product.getId(), AlertType.LOW_STOCK))
                    .hasSize(1);

            product.setName("Claw Hammer");
            store.products().save(product);
            category.setDescription("Hand tools");
            store.categories().save(category);
            supplier.setPhone("555");
            store.suppliers().save(supplier);

            store.flush();
        }

        try (InventoryStore reopened = open(backend, dir)) {
            if ("memory".equals(backend)) {
                return;
            }
            assertThat(reopened.products().findBySku("TOOL-1")).isPresent();
            assertThat(reopened.categories().findByName("Tools")).isPresent();
            assertThat(reopened.suppliers().findByName("Acme")).isPresent();
            assertThat(reopened.movements().findAll()).hasSize(1);
            assertThat(reopened.alerts().findAll()).hasSize(1);
        }
    }

    private InventoryStore open(String backend, Path dir) {
        return switch (backend) {
            case "json" -> new JsonInventoryStore(dir.resolve("store.json"));
            case "sqlite" -> new SqliteInventoryStore(dir.resolve("store.db"));
            default -> new InMemoryInventoryStore();
        };
    }
}
