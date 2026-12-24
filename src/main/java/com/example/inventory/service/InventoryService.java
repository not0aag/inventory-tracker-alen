package com.example.inventory.service;

import com.example.inventory.alert.AlertEngine;
import com.example.inventory.config.AppConfig;
import com.example.inventory.model.InsufficientStockException;
import com.example.inventory.model.MovementType;
import com.example.inventory.model.NotFoundException;
import com.example.inventory.model.Page;
import com.example.inventory.model.Product;
import com.example.inventory.model.ProductQuery;
import com.example.inventory.model.StockMovement;
import com.example.inventory.model.ValidationException;
import com.example.inventory.repository.InventoryStore;
import com.example.inventory.util.Money;
import com.example.inventory.util.Validators;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/** Core inventory operations, including the original threshold and low-stock alert semantics. */
public final class InventoryService {

    private final InventoryStore store;
    private final CatalogService catalog;
    private final AlertEngine alerts;
    private final AppConfig config;
    private final Clock clock;
    private final ConcurrentHashMap<Long, Object> locks = new ConcurrentHashMap<>();

    public InventoryService(
            InventoryStore store,
            CatalogService catalog,
            AlertEngine alerts,
            AppConfig config,
            Clock clock) {
        this.store = store;
        this.catalog = catalog;
        this.alerts = alerts;
        this.config = config;
        this.clock = clock;
    }

    public Product addProduct(Product draft) {
        Product product = draft.copy();
        validateProduct(product, true);
        Instant now = clock.instant();
        product.setCreatedAt(now);
        product.setUpdatedAt(now);
        product.setActive(true);
        product.setVersion(1);
        if (product.getStockByLocation().isEmpty()) {
            String location = Validators.normalizeLocation(product.getLocation());
            product.setLocation(location);
            product.getStockByLocation().put(location, product.getQuantityOnHand());
        } else {
            product.recalculateQuantity();
        }
        Product saved = store.products().save(product);
        if (saved.getQuantityOnHand() != 0) {
            recordMovement(
                    saved,
                    MovementType.RECEIVE,
                    saved.getQuantityOnHand(),
                    saved.getLocation(),
                    null,
                    null,
                    "Initial stock",
                    null,
                    config.getActor());
        }
        alerts.evaluate(saved);
        return saved;
    }

    public Product updateProduct(long id, Product changes) {
        Product product = requireProduct(id);
        if (changes.getSku() != null) {
            product.setSku(Validators.normalizeSku(changes.getSku()));
        }
        if (changes.getName() != null) {
            product.setName(Validators.requireText(changes.getName(), "Name"));
        }
        if (changes.getDescription() != null) {
            product.setDescription(Validators.optionalText(changes.getDescription()));
        }
        if (changes.getCategoryId() != null) {
            catalog.requireCategory(changes.getCategoryId());
            product.setCategoryId(changes.getCategoryId());
        }
        if (changes.getSupplierId() != null) {
            catalog.requireSupplier(changes.getSupplierId());
            product.setSupplierId(changes.getSupplierId());
        }
        if (changes.getUnitPrice() != null) {
            product.setUnitPrice(Money.of(changes.getUnitPrice()));
        }
        if (changes.getCostPrice() != null) {
            product.setCostPrice(Money.of(changes.getCostPrice()));
        }
        if (changes.getReorderPoint() >= 0
                && changes.getName() == null
                && changes.getSku() == null) {
            // handled below through explicit fields from CLI/API using sentinel? keep simple:
        }
        product.setReorderPoint(
                changes.getReorderPoint() != 0 || product.getReorderPoint() == 0
                        ? (changes.getReorderPoint() >= 0
                                ? changes.getReorderPoint()
                                : product.getReorderPoint())
                        : product.getReorderPoint());
        // The CLI/API always send a full product snapshot for updates.
        if (changes.getReorderQuantity() > 0) {
            product.setReorderQuantity(changes.getReorderQuantity());
        }
        if (changes.getMaxStock() != null) {
            product.setMaxStock(changes.getMaxStock());
        }
        if (changes.getUnitOfMeasure() != null) {
            product.setUnitOfMeasure(Validators.requireText(changes.getUnitOfMeasure(), "Unit"));
        }
        if (changes.getBarcode() != null) {
            product.setBarcode(Validators.optionalText(changes.getBarcode()));
        }
        validateProduct(product, false);
        product.setUpdatedAt(clock.instant());
        product.setVersion(product.getVersion() + 1);
        return store.products().save(product);
    }

    public Product replaceProduct(Product updated) {
        Product existing = requireProduct(updated.getId());
        updated.setQuantityOnHand(existing.getQuantityOnHand());
        updated.setStockByLocation(existing.getStockByLocation());
        updated.setLocation(existing.getLocation());
        updated.setCreatedAt(existing.getCreatedAt());
        updated.setActive(existing.isActive());
        updated.setVersion(existing.getVersion() + 1);
        updated.setUpdatedAt(clock.instant());
        validateProduct(updated, false);
        return store.products().save(updated);
    }

    public Product deactivate(long id) {
        Product product = requireProduct(id);
        product.setActive(false);
        product.setUpdatedAt(clock.instant());
        product.setVersion(product.getVersion() + 1);
        return store.products().save(product);
    }

    public Product receive(
            String skuOrId,
            int quantity,
            String location,
            String reason,
            String reference,
            String actor) {
        Validators.requirePositive(quantity, "Quantity");
        return mutate(
                skuOrId,
                product -> {
                    String loc = resolveLocation(product, location);
                    addStock(product, loc, quantity);
                    return recordAndAlert(
                            product,
                            MovementType.RECEIVE,
                            quantity,
                            loc,
                            null,
                            null,
                            reason,
                            reference,
                            actor);
                });
    }

    public Product issue(
            String skuOrId,
            int quantity,
            String location,
            String reason,
            String reference,
            String actor) {
        Validators.requirePositive(quantity, "Quantity");
        return mutate(
                skuOrId,
                product -> {
                    String loc = resolveLocation(product, location);
                    int available = product.quantityAt(loc);
                    if (available < quantity && !config.isBackordersEnabled()) {
                        throw new InsufficientStockException(product.getSku(), quantity, available);
                    }
                    addStock(product, loc, -quantity);
                    if (product.getQuantityOnHand() < 0 && !config.isBackordersEnabled()) {
                        throw new InsufficientStockException(
                                product.getSku(), quantity, product.getQuantityOnHand() + quantity);
                    }
                    return recordAndAlert(
                            product,
                            MovementType.ISSUE,
                            -quantity,
                            loc,
                            null,
                            null,
                            reason,
                            reference,
                            actor);
                });
    }

    public Product adjust(
            String skuOrId, int newQuantity, String location, String reason, String actor) {
        Validators.requireNonNegative(newQuantity, "Quantity");
        return mutate(
                skuOrId,
                product -> {
                    String loc = resolveLocation(product, location);
                    int current = product.quantityAt(loc);
                    int delta = newQuantity - current;
                    product.getStockByLocation().put(loc, newQuantity);
                    product.recalculateQuantity();
                    return recordAndAlert(
                            product,
                            MovementType.ADJUST,
                            delta,
                            loc,
                            null,
                            null,
                            reason == null ? "Adjustment" : reason,
                            null,
                            actor);
                });
    }

    public Product transfer(
            String skuOrId, int quantity, String from, String to, String reason, String actor) {
        Validators.requirePositive(quantity, "Quantity");
        String fromLoc = Validators.normalizeLocation(from);
        String toLoc = Validators.normalizeLocation(to);
        if (fromLoc.equals(toLoc)) {
            throw new ValidationException("Transfer locations must be different");
        }
        return mutate(
                skuOrId,
                product -> {
                    int available = product.quantityAt(fromLoc);
                    if (available < quantity) {
                        throw new InsufficientStockException(product.getSku(), quantity, available);
                    }
                    addStock(product, fromLoc, -quantity);
                    addStock(product, toLoc, quantity);
                    product.setLocation(toLoc);
                    return recordAndAlert(
                            product,
                            MovementType.TRANSFER,
                            quantity,
                            toLoc,
                            fromLoc,
                            toLoc,
                            reason,
                            null,
                            actor);
                });
    }

    public Product returnStock(
            String skuOrId,
            int quantity,
            String location,
            String reason,
            String reference,
            String actor) {
        Validators.requirePositive(quantity, "Quantity");
        return mutate(
                skuOrId,
                product -> {
                    String loc = resolveLocation(product, location);
                    addStock(product, loc, quantity);
                    return recordAndAlert(
                            product,
                            MovementType.RETURN,
                            quantity,
                            loc,
                            null,
                            null,
                            reason,
                            reference,
                            actor);
                });
    }

    public Product requireProduct(long id) {
        return store.products()
                .findById(id)
                .orElseThrow(() -> new NotFoundException("Product not found: " + id));
    }

    public Product requireBySkuOrId(String skuOrId) {
        if (skuOrId == null || skuOrId.isBlank()) {
            throw new ValidationException("Product SKU or id is required");
        }
        String value = skuOrId.trim();
        if (value.chars().allMatch(Character::isDigit)) {
            return requireProduct(Long.parseLong(value));
        }
        return store.products()
                .findBySku(value.toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new NotFoundException("Product not found: " + value));
    }

    public Page<Product> search(ProductQuery query) {
        List<Product> filtered = new ArrayList<>();
        for (Product product : store.products().findAll()) {
            if (matches(product, query)) {
                filtered.add(product);
            }
        }
        Comparator<Product> comparator = comparator(query);
        filtered.sort(comparator);
        int total = filtered.size();
        int from = Math.min(query.getOffset(), total);
        int to = Math.min(from + query.getLimit(), total);
        return new Page<>(filtered.subList(from, to), total, query.getOffset(), query.getLimit());
    }

    public List<StockMovement> movementsFor(String skuOrId) {
        Product product = requireBySkuOrId(skuOrId);
        return store.movements().findByProductId(product.getId());
    }

    public List<StockMovement> allMovements() {
        return store.movements().findAll();
    }

    /** Original {@code checkStockLevel}: true when quantity on hand is at least the threshold. */
    public boolean checkStockLevel(String skuOrId, int threshold) {
        return requireBySkuOrId(skuOrId).checkStockLevel(threshold);
    }

    /** Original {@code alertLowStock}: message when quantity is strictly below the threshold. */
    public String alertLowStock(String skuOrId, int threshold) {
        return alerts.alertLowStock(requireBySkuOrId(skuOrId), threshold);
    }

    public boolean isAboveThreshold(Product product, int threshold) {
        return product.checkStockLevel(threshold);
    }

    private Product mutate(String skuOrId, ProductMutator mutator) {
        Product current = requireBySkuOrId(skuOrId);
        Object lock = locks.computeIfAbsent(current.getId(), id -> new Object());
        synchronized (lock) {
            Product product = requireProduct(current.getId());
            if (!product.isActive()) {
                throw new ValidationException("Product is inactive: " + product.getSku());
            }
            return mutator.apply(product);
        }
    }

    private Product recordAndAlert(
            Product product,
            MovementType type,
            int quantity,
            String location,
            String from,
            String to,
            String reason,
            String reference,
            String actor) {
        product.setUpdatedAt(clock.instant());
        product.setVersion(product.getVersion() + 1);
        Product saved = store.products().save(product);
        recordMovement(saved, type, quantity, location, from, to, reason, reference, actor);
        alerts.evaluate(saved);
        return saved;
    }

    private void recordMovement(
            Product product,
            MovementType type,
            int quantity,
            String location,
            String from,
            String to,
            String reason,
            String reference,
            String actor) {
        StockMovement movement = new StockMovement();
        movement.setProductId(product.getId());
        movement.setSku(product.getSku());
        movement.setType(type);
        movement.setQuantity(quantity);
        movement.setQuantityAfter(product.getQuantityOnHand());
        movement.setLocation(location);
        movement.setFromLocation(from);
        movement.setToLocation(to);
        movement.setReason(reason);
        movement.setReference(reference);
        movement.setActor(actor == null || actor.isBlank() ? config.getActor() : actor);
        movement.setTimestamp(clock.instant());
        store.movements().save(movement);
    }

    private void addStock(Product product, String location, int delta) {
        int next = product.quantityAt(location) + delta;
        if (next < 0 && !config.isBackordersEnabled()) {
            throw new InsufficientStockException(
                    product.getSku(), -delta, product.quantityAt(location));
        }
        product.getStockByLocation().put(location, next);
        product.recalculateQuantity();
        product.setLocation(location);
    }

    private String resolveLocation(Product product, String location) {
        if (location == null || location.isBlank()) {
            return product.getLocation() == null
                    ? Validators.normalizeLocation(config.getDefaultLocation())
                    : product.getLocation();
        }
        return Validators.normalizeLocation(location);
    }

    private void validateProduct(Product product, boolean creating) {
        product.setSku(Validators.normalizeSku(product.getSku()));
        product.setName(Validators.requireText(product.getName(), "Name"));
        product.setDescription(Validators.optionalText(product.getDescription()));
        product.setUnitPrice(Money.of(product.getUnitPrice()));
        product.setCostPrice(Money.of(product.getCostPrice()));
        Money.requireNonNegative(product.getUnitPrice(), "Unit price");
        Money.requireNonNegative(product.getCostPrice(), "Cost price");
        Validators.requireNonNegative(product.getQuantityOnHand(), "Quantity");
        Validators.requireNonNegative(product.getReorderPoint(), "Reorder point");
        Validators.requireNonNegative(product.getReorderQuantity(), "Reorder quantity");
        if (product.getMaxStock() != null) {
            Validators.requireNonNegative(product.getMaxStock(), "Max stock");
        }
        if (product.getUnitOfMeasure() == null || product.getUnitOfMeasure().isBlank()) {
            product.setUnitOfMeasure("ea");
        }
        product.setBarcode(Validators.optionalText(product.getBarcode()));
        product.setLocation(Validators.normalizeLocation(product.getLocation()));
        if (product.getCategoryId() != null) {
            catalog.requireCategory(product.getCategoryId());
        }
        if (product.getSupplierId() != null) {
            catalog.requireSupplier(product.getSupplierId());
        }
        store.products()
                .findBySku(product.getSku())
                .filter(existing -> creating || existing.getId() != product.getId())
                .ifPresent(
                        existing -> {
                            throw new ValidationException(
                                    "SKU already exists: " + product.getSku());
                        });
    }

    private boolean matches(Product product, ProductQuery query) {
        if (query.getActive() != null && product.isActive() != query.getActive()) {
            return false;
        }
        if (query.getCategoryId() != null
                && (product.getCategoryId() == null
                        || !query.getCategoryId().equals(product.getCategoryId()))) {
            return false;
        }
        if (query.getSupplierId() != null
                && (product.getSupplierId() == null
                        || !query.getSupplierId().equals(product.getSupplierId()))) {
            return false;
        }
        if (query.getStatus() != null && product.stockStatus() != query.getStatus()) {
            return false;
        }
        if (query.getLocation() != null
                && product.quantityAt(Validators.normalizeLocation(query.getLocation())) <= 0) {
            return false;
        }
        if (query.getSearch() != null && !query.getSearch().isBlank()) {
            String needle = query.getSearch().toLowerCase(Locale.ROOT);
            String haystack =
                    (product.getSku()
                                    + " "
                                    + product.getName()
                                    + " "
                                    + (product.getDescription() == null
                                            ? ""
                                            : product.getDescription())
                                    + " "
                                    + (product.getBarcode() == null ? "" : product.getBarcode()))
                            .toLowerCase(Locale.ROOT);
            return haystack.contains(needle);
        }
        return true;
    }

    private Comparator<Product> comparator(ProductQuery query) {
        Comparator<Product> comparator =
                switch (query.getSortField()) {
                    case NAME ->
                            Comparator.comparing(Product::getName, String.CASE_INSENSITIVE_ORDER);
                    case QUANTITY -> Comparator.comparingInt(Product::getQuantityOnHand);
                    case PRICE -> Comparator.comparing(Product::getUnitPrice);
                    case UPDATED ->
                            Comparator.comparing(
                                    Product::getUpdatedAt,
                                    Comparator.nullsLast(Comparator.naturalOrder()));
                    case SKU ->
                            Comparator.comparing(Product::getSku, String.CASE_INSENSITIVE_ORDER);
                };
        return query.isAscending() ? comparator : comparator.reversed();
    }

    @FunctionalInterface
    private interface ProductMutator {
        Product apply(Product product);
    }
}
