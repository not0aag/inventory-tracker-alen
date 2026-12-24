package com.example.inventory.repository.memory;

import com.example.inventory.model.Category;
import com.example.inventory.repository.CategoryRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public final class InMemoryCategoryRepository implements CategoryRepository {

    private final Map<Long, Category> byId = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong(1);

    @Override
    public Category save(Category category) {
        Category stored = category.copy();
        if (stored.getId() <= 0) {
            stored.setId(nextId());
        } else {
            sequence.updateAndGet(current -> Math.max(current, stored.getId() + 1));
        }
        byId.put(stored.getId(), stored);
        return stored.copy();
    }

    @Override
    public Optional<Category> findById(long id) {
        Category category = byId.get(id);
        return category == null ? Optional.empty() : Optional.of(category.copy());
    }

    @Override
    public Optional<Category> findByName(String name) {
        if (name == null) {
            return Optional.empty();
        }
        return byId.values().stream()
                .filter(c -> name.equalsIgnoreCase(c.getName()))
                .findFirst()
                .map(Category::copy);
    }

    @Override
    public List<Category> findAll() {
        List<Category> categories = new ArrayList<>();
        byId.values().stream()
                .sorted(Comparator.comparingLong(Category::getId))
                .map(Category::copy)
                .forEach(categories::add);
        return categories;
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
