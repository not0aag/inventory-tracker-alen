package com.example.inventory.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.inventory.AppContext;
import com.example.inventory.config.AppConfig;
import com.example.inventory.model.Product;
import com.example.inventory.util.Money;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PersistenceRestartTest {

    @TempDir Path tempDir;

    @ParameterizedTest
    @ValueSource(strings = {"sqlite", "json"})
    void dataSurvivesRestart(String backend) {
        AppConfig config = new AppConfig();
        config.setStorageBackend(backend);
        config.setDataDir(tempDir.resolve(backend));
        try (AppContext app = new AppContext(config)) {
            Product product = new Product();
            product.setSku("SAVE-1");
            product.setName("Persisted");
            product.setUnitPrice(Money.of("2.00"));
            product.setCostPrice(Money.of("1.00"));
            product.setQuantityOnHand(9);
            product.setReorderPoint(2);
            product.setReorderQuantity(4);
            app.inventory().addProduct(product);
            app.inventory().issue("SAVE-1", 2, "MAIN", "Sale", "SO-1", "tester");
        }
        try (AppContext reopened = new AppContext(config)) {
            Product product = reopened.inventory().requireBySkuOrId("SAVE-1");
            assertThat(product.getQuantityOnHand()).isEqualTo(7);
            assertThat(reopened.inventory().movementsFor("SAVE-1")).isNotEmpty();
        }
    }
}
