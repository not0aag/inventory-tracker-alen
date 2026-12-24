package com.example.inventory.repository;

import com.example.inventory.model.Category;
import java.util.List;
import java.util.Optional;

public interface CategoryRepository {

    Category save(Category category);

    Optional<Category> findById(long id);

    Optional<Category> findByName(String name);

    List<Category> findAll();

    boolean delete(long id);

    long nextId();
}
