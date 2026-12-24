package com.example.inventory.repository.memory;

import com.example.inventory.model.Product;
import com.example.inventory.repository.ProductRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public final class InMemoryProductRepository implements ProductRepository {

    private final Map<Long, Product> byId = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong(1);

    @Override
    public Product save(Product product) {
        Product stored = product.copy();
        if (stored.getId() <= 0) {
            stored.setId(nextId());
        } else {
            sequence.updateAndGet(current -> Math.max(current, stored.getId() + 1));
        }
        byId.put(stored.getId(), stored);
        return stored.copy();
    }

    @Override
    public Optional<Product> findById(long id) {
        Product product = byId.get(id);
        return product == null ? Optional.empty() : Optional.of(product.copy());
    }

    @Override
    public Optional<Product> findBySku(String sku) {
        if (sku == null) {
            return Optional.empty();
        }
        String needle = sku.toUpperCase(Locale.ROOT);
        return byId.values().stream()
                .filter(p -> needle.equals(p.getSku()))
                .findFirst()
                .map(Product::copy);
    }

    @Override
    public List<Product> findAll() {
        List<Product> products = new ArrayList<>();
        byId.values().stream()
                .sorted(Comparator.comparingLong(Product::getId))
                .map(Product::copy)
                .forEach(products::add);
        return products;
    }

    @Override
    public boolean delete(long id) {
        return byId.remove(id) != null;
    }

    @Override
    public long nextId() {
        return sequence.getAndIncrement();
    }
}
