package com.example.inventory;

import com.example.inventory.alert.AlertChannel;
import com.example.inventory.alert.AlertEngine;
import com.example.inventory.alert.LogFileAlertChannel;
import com.example.inventory.alert.WebhookAlertChannel;
import com.example.inventory.config.AppConfig;
import com.example.inventory.io.ImportExportService;
import com.example.inventory.report.ReportService;
import com.example.inventory.repository.InventoryStore;
import com.example.inventory.repository.StoreFactory;
import com.example.inventory.service.CatalogService;
import com.example.inventory.service.InventoryService;
import com.example.inventory.service.SeedService;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

/** Wires configuration, storage, and services for CLI, API, and tests. */
public final class AppContext implements AutoCloseable {

    private final AppConfig config;
    private final InventoryStore store;
    private final CatalogService catalog;
    private final InventoryService inventory;
    private final AlertEngine alerts;
    private final ReportService reports;
    private final ImportExportService io;
    private final SeedService seed;
    private final Clock clock;

    public AppContext(AppConfig config) {
        this(config, Clock.systemUTC(), StoreFactory.open(config), List.of());
    }

    public AppContext(
            AppConfig config, Clock clock, InventoryStore store, List<AlertChannel> extraChannels) {
        this.config = config;
        this.clock = clock;
        this.store = store;
        this.catalog = new CatalogService(store, clock);
        List<AlertChannel> channels = new ArrayList<>(extraChannels);
        channels.add(new LogFileAlertChannel(config.getAlertLogFile()));
        if (config.getWebhookUrl() != null && !config.getWebhookUrl().isBlank()) {
            channels.add(new WebhookAlertChannel(config.getWebhookUrl()));
        }
        this.alerts = new AlertEngine(store, clock, config.getDeadStockDays(), channels);
        this.inventory = new InventoryService(store, catalog, alerts, config, clock);
        this.reports = new ReportService(store, clock);
        this.io = new ImportExportService(store, inventory, catalog);
        this.seed = new SeedService(store, catalog, inventory, clock);
        if (config.isSeedOnEmpty() && seed.isEmpty()) {
            seed.seedDemoData();
        }
    }

    public static AppContext inMemory() {
        AppConfig config = new AppConfig();
        config.setStorageBackend("memory");
        config.setDataDir(
                java.nio.file.Path.of(System.getProperty("java.io.tmpdir"), "stockpilot-test"));
        return new AppContext(
                config,
                Clock.systemUTC(),
                new com.example.inventory.repository.memory.InMemoryInventoryStore(),
                List.of());
    }

    public AppConfig config() {
        return config;
    }

    public InventoryStore store() {
        return store;
    }

    public CatalogService catalog() {
        return catalog;
    }

    public InventoryService inventory() {
        return inventory;
    }

    public AlertEngine alerts() {
        return alerts;
    }

    public ReportService reports() {
        return reports;
    }

    public ImportExportService io() {
        return io;
    }

    public SeedService seed() {
        return seed;
    }

    public Clock clock() {
        return clock;
    }

    @Override
    public void close() {
        store.close();
    }
}
