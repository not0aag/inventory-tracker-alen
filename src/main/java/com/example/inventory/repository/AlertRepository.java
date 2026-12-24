package com.example.inventory.repository;

import com.example.inventory.model.Alert;
import com.example.inventory.model.AlertType;
import java.util.List;
import java.util.Optional;

public interface AlertRepository {

    Alert save(Alert alert);

    Optional<Alert> findById(long id);

    List<Alert> findAll();

    List<Alert> findOpenByProductAndType(long productId, AlertType type);

    long nextId();
}
