package com.example.inventory.repository.memory;

import com.example.inventory.repository.AlertRepository;
import com.example.inventory.repository.CategoryRepository;
import com.example.inventory.repository.InventoryStore;
import com.example.inventory.repository.MovementRepository;
import com.example.inventory.repository.ProductRepository;
import com.example.inventory.repository.SupplierRepository;

public final class InMemoryInventoryStore implements InventoryStore {

    private final ProductRepository products = new InMemoryProductRepository();
    private final CategoryRepository categories = new InMemoryCategoryRepository();
    private final SupplierRepository suppliers = new InMemorySupplierRepository();
    private final MovementRepository movements = new InMemoryMovementRepository();
    private final AlertRepository alerts = new InMemoryAlertRepository();

    @Override
    public ProductRepository products() {
        return products;
    }

    @Override
    public CategoryRepository categories() {
        return categories;
    }

    @Override
    public SupplierRepository suppliers() {
        return suppliers;
    }

    @Override
    public MovementRepository movements() {
        return movements;
    }

    @Override
    public AlertRepository alerts() {
        return alerts;
    }

    @Override
    public String backendName() {
        return "memory";
    }

    @Override
    public void flush() {
        // In-memory storage has nothing to persist.
    }

    @Override
    public void close() {
        flush();
    }
}
