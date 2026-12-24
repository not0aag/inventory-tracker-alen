package com.example.inventory.repository.memory;

import com.example.inventory.model.MovementType;
import com.example.inventory.model.StockMovement;
import com.example.inventory.repository.MovementRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public final class InMemoryMovementRepository implements MovementRepository {

    private final Map<Long, StockMovement> byId = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong(1);

    @Override
    public StockMovement save(StockMovement movement) {
        StockMovement stored = movement.copy();
        if (stored.getId() <= 0) {
            stored.setId(nextId());
        } else {
            sequence.updateAndGet(current -> Math.max(current, stored.getId() + 1));
        }
        byId.put(stored.getId(), stored);
        return stored.copy();
    }

    @Override
    public Optional<StockMovement> findById(long id) {
        StockMovement movement = byId.get(id);
        return movement == null ? Optional.empty() : Optional.of(movement.copy());
    }

    @Override
    public List<StockMovement> findAll() {
        return sortedCopy(byId.values().stream().toList());
    }

    @Override
    public List<StockMovement> findByProductId(long productId) {
        return sortedCopy(
                byId.values().stream().filter(m -> m.getProductId() == productId).toList());
    }

    @Override
    public List<StockMovement> findByProductAndRange(long productId, Instant from, Instant to) {
        return sortedCopy(
                byId.values().stream()
                        .filter(m -> m.getProductId() == productId)
                        .filter(m -> from == null || !m.getTimestamp().isBefore(from))
                        .filter(m -> to == null || !m.getTimestamp().isAfter(to))
                        .toList());
    }

    @Override
    public List<StockMovement> findByType(MovementType type) {
        return sortedCopy(byId.values().stream().filter(m -> m.getType() == type).toList());
    }

    @Override
    public long nextId() {
        return sequence.getAndIncrement();
    }

    private static List<StockMovement> sortedCopy(List<StockMovement> source) {
        List<StockMovement> copy = new ArrayList<>();
        source.stream()
                .sorted(
                        Comparator.comparing(StockMovement::getTimestamp)
                                .thenComparingLong(StockMovement::getId))
                .map(StockMovement::copy)
                .forEach(copy::add);
        return copy;
    }
}
