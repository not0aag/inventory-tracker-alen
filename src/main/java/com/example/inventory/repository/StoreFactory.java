package com.example.inventory.repository;

import com.example.inventory.config.AppConfig;
import com.example.inventory.model.ValidationException;
import com.example.inventory.repository.json.JsonInventoryStore;
import com.example.inventory.repository.memory.InMemoryInventoryStore;
import com.example.inventory.repository.sqlite.SqliteInventoryStore;

public final class StoreFactory {

    private StoreFactory() {}

    public static InventoryStore open(AppConfig config) {
        return switch (config.getStorageBackend()) {
            case MEMORY -> new InMemoryInventoryStore();
            case JSON -> new JsonInventoryStore(config.jsonPath());
            case SQLITE -> new SqliteInventoryStore(config.sqlitePath());
        };
    }

    public static InventoryStore open(String backend, AppConfig config) {
        if (backend == null || backend.isBlank()) {
            return open(config);
        }
        try {
            config.setStorageBackend(backend);
        } catch (IllegalArgumentException ex) {
            throw new ValidationException("Unknown storage backend: " + backend);
        }
        return open(config);
    }
}
