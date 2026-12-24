package com.example.inventory.repository;

import com.example.inventory.model.Supplier;
import java.util.List;
import java.util.Optional;

public interface SupplierRepository {

    Supplier save(Supplier supplier);

    Optional<Supplier> findById(long id);

    Optional<Supplier> findByName(String name);

    List<Supplier> findAll();

    boolean delete(long id);

    long nextId();
}
