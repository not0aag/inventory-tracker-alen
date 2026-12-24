package com.example.inventory.service;

import com.example.inventory.model.Category;
import com.example.inventory.model.NotFoundException;
import com.example.inventory.model.Supplier;
import com.example.inventory.model.ValidationException;
import com.example.inventory.repository.InventoryStore;
import com.example.inventory.util.Validators;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

/** Category and supplier catalog operations. */
public final class CatalogService {

    private final InventoryStore store;
    private final Clock clock;

    public CatalogService(InventoryStore store, Clock clock) {
        this.store = store;
        this.clock = clock;
    }

    public Category addCategory(String name, String description) {
        String normalized = Validators.requireText(name, "Category name");
        store.categories()
                .findByName(normalized)
                .ifPresent(
                        existing -> {
                            throw new ValidationException("Category already exists: " + normalized);
                        });
        Instant now = clock.instant();
        Category category = new Category();
        category.setName(normalized);
        category.setDescription(Validators.optionalText(description));
        category.setCreatedAt(now);
        category.setUpdatedAt(now);
        return store.categories().save(category);
    }

    public Category updateCategory(long id, String name, String description) {
        Category category = requireCategory(id);
        if (name != null) {
            String normalized = Validators.requireText(name, "Category name");
            store.categories()
                    .findByName(normalized)
                    .filter(existing -> existing.getId() != id)
                    .ifPresent(
                            existing -> {
                                throw new ValidationException(
                                        "Category already exists: " + normalized);
                            });
            category.setName(normalized);
        }
        if (description != null) {
            category.setDescription(Validators.optionalText(description));
        }
        category.setUpdatedAt(clock.instant());
        return store.categories().save(category);
    }

    public Category requireCategory(long id) {
        return store.categories()
                .findById(id)
                .orElseThrow(() -> new NotFoundException("Category not found: " + id));
    }

    public Category requireCategoryByName(String name) {
        return store.categories()
                .findByName(name)
                .orElseThrow(() -> new NotFoundException("Category not found: " + name));
    }

    public List<Category> listCategories() {
        return store.categories().findAll();
    }

    public void deleteCategory(long id) {
        requireCategory(id);
        boolean inUse =
                store.products().findAll().stream()
                        .anyMatch(p -> p.getCategoryId() != null && p.getCategoryId() == id);
        if (inUse) {
            throw new ValidationException("Category is assigned to one or more products");
        }
        store.categories().delete(id);
    }

    public Supplier addSupplier(
            String name, String contactName, String email, String phone, int leadTimeDays) {
        String normalized = Validators.requireText(name, "Supplier name");
        Validators.requireNonNegative(leadTimeDays, "Lead time");
        Validators.requireEmail(email);
        store.suppliers()
                .findByName(normalized)
                .ifPresent(
                        existing -> {
                            throw new ValidationException("Supplier already exists: " + normalized);
                        });
        Instant now = clock.instant();
        Supplier supplier = new Supplier();
        supplier.setName(normalized);
        supplier.setContactName(Validators.optionalText(contactName));
        supplier.setEmail(Validators.optionalText(email));
        supplier.setPhone(Validators.optionalText(phone));
        supplier.setLeadTimeDays(leadTimeDays);
        supplier.setActive(true);
        supplier.setCreatedAt(now);
        supplier.setUpdatedAt(now);
        return store.suppliers().save(supplier);
    }

    public Supplier updateSupplier(
            long id,
            String name,
            String contactName,
            String email,
            String phone,
            Integer leadTimeDays,
            Boolean active) {
        Supplier supplier = requireSupplier(id);
        if (name != null) {
            String normalized = Validators.requireText(name, "Supplier name");
            store.suppliers()
                    .findByName(normalized)
                    .filter(existing -> existing.getId() != id)
                    .ifPresent(
                            existing -> {
                                throw new ValidationException(
                                        "Supplier already exists: " + normalized);
                            });
            supplier.setName(normalized);
        }
        if (contactName != null) {
            supplier.setContactName(Validators.optionalText(contactName));
        }
        if (email != null) {
            Validators.requireEmail(email);
            supplier.setEmail(Validators.optionalText(email));
        }
        if (phone != null) {
            supplier.setPhone(Validators.optionalText(phone));
        }
        if (leadTimeDays != null) {
            Validators.requireNonNegative(leadTimeDays, "Lead time");
            supplier.setLeadTimeDays(leadTimeDays);
        }
        if (active != null) {
            supplier.setActive(active);
        }
        supplier.setUpdatedAt(clock.instant());
        return store.suppliers().save(supplier);
    }

    public Supplier requireSupplier(long id) {
        return store.suppliers()
                .findById(id)
                .orElseThrow(() -> new NotFoundException("Supplier not found: " + id));
    }

    public Supplier requireSupplierByName(String name) {
        return store.suppliers()
                .findByName(name)
                .orElseThrow(() -> new NotFoundException("Supplier not found: " + name));
    }

    public List<Supplier> listSuppliers() {
        return store.suppliers().findAll();
    }

    public Supplier deactivateSupplier(long id) {
        return updateSupplier(id, null, null, null, null, null, false);
    }
}
