package com.example.inventory.repository;

import com.example.inventory.model.Product;
import java.util.List;
import java.util.Optional;

public interface ProductRepository {

    Product save(Product product);

    Optional<Product> findById(long id);

    Optional<Product> findBySku(String sku);

    List<Product> findAll();

    boolean delete(long id);

    long nextId();
}
