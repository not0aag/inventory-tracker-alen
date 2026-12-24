package com.example.inventory.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.Properties;
import org.junit.jupiter.api.Test;

class AppConfigTest {

    @Test
    void loadsOverridesAndPaths() {
        AppConfig config = new AppConfig();
        Properties properties = new Properties();
        properties.setProperty("storage.backend", "json");
        properties.setProperty("storage.data-dir", "/tmp/stockpilot-config");
        properties.setProperty("inventory.backorders-enabled", "true");
        properties.setProperty("server.port", "9090");
        config.apply(properties);
        assertThat(config.getStorageBackend()).isEqualTo(AppConfig.StorageBackend.JSON);
        assertThat(config.jsonPath()).isEqualTo(Path.of("/tmp/stockpilot-config/stockpilot.json"));
        assertThat(config.isBackordersEnabled()).isTrue();
        assertThat(config.getServerPort()).isEqualTo(9090);
        config.setColor(true);
        config.setStorageBackend("memory");
        assertThat(config.getStorageBackend()).isEqualTo(AppConfig.StorageBackend.MEMORY);
        config.setActor("qa");
        config.setDeadStockDays(30);
        config.setWebhookUrl("http://example.invalid/hook");
        config.setServerHost("0.0.0.0");
        config.setSeedOnEmpty(true);
        config.applyEnvironment();
        assertThat(config.getActor()).isEqualTo("qa");
        assertThat(AppConfig.loadDefaults().getDefaultLocation()).isEqualTo("MAIN");
    }
}
