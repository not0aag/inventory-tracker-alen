package com.example.inventory.repository.memory;

import com.example.inventory.model.Supplier;
import com.example.inventory.repository.SupplierRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public final class InMemorySupplierRepository implements SupplierRepository {

    private final Map<Long, Supplier> byId = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong(1);

    @Override
    public Supplier save(Supplier supplier) {
        Supplier stored = supplier.copy();
        if (stored.getId() <= 0) {
            stored.setId(nextId());
        } else {
            sequence.updateAndGet(current -> Math.max(current, stored.getId() + 1));
        }
        byId.put(stored.getId(), stored);
        return stored.copy();
    }

    @Override
    public Optional<Supplier> findById(long id) {
        Supplier supplier = byId.get(id);
        return supplier == null ? Optional.empty() : Optional.of(supplier.copy());
    }

    @Override
    public Optional<Supplier> findByName(String name) {
        if (name == null) {
            return Optional.empty();
        }
        return byId.values().stream()
                .filter(s -> name.equalsIgnoreCase(s.getName()))
                .findFirst()
                .map(Supplier::copy);
    }

    @Override
    public List<Supplier> findAll() {
        List<Supplier> suppliers = new ArrayList<>();
        byId.values().stream()
                .sorted(Comparator.comparingLong(Supplier::getId))
                .map(Supplier::copy)
                .forEach(suppliers::add);
        return suppliers;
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
