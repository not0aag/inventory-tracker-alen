package com.example.inventory.repository.memory;

import com.example.inventory.model.Alert;
import com.example.inventory.model.AlertType;
import com.example.inventory.repository.AlertRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public final class InMemoryAlertRepository implements AlertRepository {

    private final Map<Long, Alert> byId = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong(1);

    @Override
    public Alert save(Alert alert) {
        Alert stored = alert.copy();
        if (stored.getId() <= 0) {
            stored.setId(nextId());
        } else {
            sequence.updateAndGet(current -> Math.max(current, stored.getId() + 1));
        }
        byId.put(stored.getId(), stored);
        return stored.copy();
    }

    @Override
    public Optional<Alert> findById(long id) {
        Alert alert = byId.get(id);
        return alert == null ? Optional.empty() : Optional.of(alert.copy());
    }

    @Override
    public List<Alert> findAll() {
        List<Alert> alerts = new ArrayList<>();
        byId.values().stream()
                .sorted(Comparator.comparing(Alert::getCreatedAt).thenComparingLong(Alert::getId))
                .map(Alert::copy)
                .forEach(alerts::add);
        return alerts;
    }

    @Override
    public List<Alert> findOpenByProductAndType(long productId, AlertType type) {
        return byId.values().stream()
                .filter(a -> a.getProductId() == productId)
                .filter(a -> a.getType() == type)
                .filter(a -> !a.isAcknowledged())
                .sorted(Comparator.comparingLong(Alert::getId))
                .map(Alert::copy)
                .toList();
    }

    @Override
    public long nextId() {
        return sequence.getAndIncrement();
    }
}
