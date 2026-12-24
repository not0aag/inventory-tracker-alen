package com.example.inventory.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.inventory.config.AppConfig;
import com.example.inventory.model.ValidationException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StoreFactoryTest {

    @TempDir Path tempDir;

    @Test
    void opensConfiguredBackends() {
        AppConfig config = new AppConfig();
        config.setDataDir(tempDir);
        try (InventoryStore memory = StoreFactory.open("memory", config)) {
            assertThat(memory.backendName()).isEqualTo("memory");
        }
        try (InventoryStore json = StoreFactory.open("json", config)) {
            assertThat(json.backendName()).isEqualTo("json");
        }
        try (InventoryStore sqlite = StoreFactory.open("sqlite", config)) {
            assertThat(sqlite.backendName()).isEqualTo("sqlite");
        }
        assertThatThrownBy(() -> StoreFactory.open("oracle", config))
                .isInstanceOf(ValidationException.class);
    }
}
