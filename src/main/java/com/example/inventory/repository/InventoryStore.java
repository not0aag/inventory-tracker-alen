package com.example.inventory.repository;

/** Aggregate persistence facade for a storage backend. */
public interface InventoryStore extends AutoCloseable {

    ProductRepository products();

    CategoryRepository categories();

    SupplierRepository suppliers();

    MovementRepository movements();

    AlertRepository alerts();

    String backendName();

    void flush();

    @Override
    void close();
}
