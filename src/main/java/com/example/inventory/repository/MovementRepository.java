package com.example.inventory.repository;

import com.example.inventory.model.MovementType;
import com.example.inventory.model.StockMovement;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface MovementRepository {

    StockMovement save(StockMovement movement);

    Optional<StockMovement> findById(long id);

    List<StockMovement> findAll();

    List<StockMovement> findByProductId(long productId);

    List<StockMovement> findByProductAndRange(long productId, Instant from, Instant to);

    List<StockMovement> findByType(MovementType type);

    long nextId();
}
