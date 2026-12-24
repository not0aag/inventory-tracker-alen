package com.example.inventory.repository.json;

import com.example.inventory.model.Alert;
import com.example.inventory.model.AlertType;
import com.example.inventory.model.Category;
import com.example.inventory.model.DomainException;
import com.example.inventory.model.MovementType;
import com.example.inventory.model.Product;
import com.example.inventory.model.StockMovement;
import com.example.inventory.model.Supplier;
import com.example.inventory.repository.AlertRepository;
import com.example.inventory.repository.CategoryRepository;
import com.example.inventory.repository.InventoryStore;
import com.example.inventory.repository.MovementRepository;
import com.example.inventory.repository.ProductRepository;
import com.example.inventory.repository.SupplierRepository;
import com.example.inventory.util.JsonMapper;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Human-readable JSON persistence. Writes go to a temp file and are then renamed so a crash cannot
 * leave a truncated document.
 */
public final class JsonInventoryStore implements InventoryStore {

    private final Path file;
    private final Object lock = new Object();
    private final JsonSnapshot snapshot;
    private final AtomicLong productSeq;
    private final AtomicLong categorySeq;
    private final AtomicLong supplierSeq;
    private final AtomicLong movementSeq;
    private final AtomicLong alertSeq;

    private final ProductRepository products = new JsonProductRepository();
    private final CategoryRepository categories = new JsonCategoryRepository();
    private final SupplierRepository suppliers = new JsonSupplierRepository();
    private final MovementRepository movements = new JsonMovementRepository();
    private final AlertRepository alerts = new JsonAlertRepository();

    public JsonInventoryStore(Path file) {
        this.file = file;
        this.snapshot = load(file);
        this.productSeq = new AtomicLong(Math.max(1, snapshot.getNextProductId()));
        this.categorySeq = new AtomicLong(Math.max(1, snapshot.getNextCategoryId()));
        this.supplierSeq = new AtomicLong(Math.max(1, snapshot.getNextSupplierId()));
        this.movementSeq = new AtomicLong(Math.max(1, snapshot.getNextMovementId()));
        this.alertSeq = new AtomicLong(Math.max(1, snapshot.getNextAlertId()));
    }

    @Override
    public ProductRepository products() {
        return products;
    }

    @Override
    public CategoryRepository categories() {
        return categories;
    }

    @Override
    public SupplierRepository suppliers() {
        return suppliers;
    }

    @Override
    public MovementRepository movements() {
        return movements;
    }

    @Override
    public AlertRepository alerts() {
        return alerts;
    }

    @Override
    public String backendName() {
        return "json";
    }

    @Override
    public void flush() {
        synchronized (lock) {
            persist();
        }
    }

    @Override
    public void close() {
        flush();
    }

    private static JsonSnapshot load(Path file) {
        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            if (!Files.exists(file) || Files.size(file) == 0) {
                return new JsonSnapshot();
            }
            return JsonMapper.mapper().readValue(file.toFile(), JsonSnapshot.class);
        } catch (IOException ex) {
            throw new DomainException("Unable to read JSON store " + file, ex);
        }
    }

    private void persist() {
        snapshot.setNextProductId(productSeq.get());
        snapshot.setNextCategoryId(categorySeq.get());
        snapshot.setNextSupplierId(supplierSeq.get());
        snapshot.setNextMovementId(movementSeq.get());
        snapshot.setNextAlertId(alertSeq.get());
        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            Path temp = file.resolveSibling(file.getFileName() + ".tmp");
            JsonMapper.mapper().writeValue(temp.toFile(), snapshot);
            try {
                Files.move(
                        temp,
                        file,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            throw new DomainException("Unable to write JSON store " + file, ex);
        }
    }

    private final class JsonProductRepository implements ProductRepository {
        @Override
        public Product save(Product product) {
            synchronized (lock) {
                Product stored = product.copy();
                if (stored.getId() <= 0) {
                    stored.setId(nextId());
                } else {
                    productSeq.updateAndGet(current -> Math.max(current, stored.getId() + 1));
                }
                snapshot.getProducts().removeIf(p -> p.getId() == stored.getId());
                snapshot.getProducts().add(stored);
                persist();
                return stored.copy();
            }
        }

        @Override
        public Optional<Product> findById(long id) {
            synchronized (lock) {
                return snapshot.getProducts().stream()
                        .filter(p -> p.getId() == id)
                        .findFirst()
                        .map(Product::copy);
            }
        }

        @Override
        public Optional<Product> findBySku(String sku) {
            if (sku == null) {
                return Optional.empty();
            }
            String needle = sku.toUpperCase(Locale.ROOT);
            synchronized (lock) {
                return snapshot.getProducts().stream()
                        .filter(p -> needle.equals(p.getSku()))
                        .findFirst()
                        .map(Product::copy);
            }
        }

        @Override
        public List<Product> findAll() {
            synchronized (lock) {
                return snapshot.getProducts().stream()
                        .sorted(Comparator.comparingLong(Product::getId))
                        .map(Product::copy)
                        .toList();
            }
        }

        @Override
        public boolean delete(long id) {
            synchronized (lock) {
                boolean removed = snapshot.getProducts().removeIf(p -> p.getId() == id);
                if (removed) {
                    persist();
                }
                return removed;
            }
        }

        @Override
        public long nextId() {
            return productSeq.getAndIncrement();
        }
    }

    private final class JsonCategoryRepository implements CategoryRepository {
        @Override
        public Category save(Category category) {
            synchronized (lock) {
                Category stored = category.copy();
                if (stored.getId() <= 0) {
                    stored.setId(nextId());
                } else {
                    categorySeq.updateAndGet(current -> Math.max(current, stored.getId() + 1));
                }
                snapshot.getCategories().removeIf(c -> c.getId() == stored.getId());
                snapshot.getCategories().add(stored);
                persist();
                return stored.copy();
            }
        }

        @Override
        public Optional<Category> findById(long id) {
            synchronized (lock) {
                return snapshot.getCategories().stream()
                        .filter(c -> c.getId() == id)
                        .findFirst()
                        .map(Category::copy);
            }
        }

        @Override
        public Optional<Category> findByName(String name) {
            if (name == null) {
                return Optional.empty();
            }
            synchronized (lock) {
                return snapshot.getCategories().stream()
                        .filter(c -> name.equalsIgnoreCase(c.getName()))
                        .findFirst()
                        .map(Category::copy);
            }
        }

        @Override
        public List<Category> findAll() {
            synchronized (lock) {
                return snapshot.getCategories().stream()
                        .sorted(Comparator.comparingLong(Category::getId))
                        .map(Category::copy)
                        .toList();
            }
        }

        @Override
        public boolean delete(long id) {
            synchronized (lock) {
                boolean removed = snapshot.getCategories().removeIf(c -> c.getId() == id);
                if (removed) {
                    persist();
                }
                return removed;
            }
        }

        @Override
        public long nextId() {
            return categorySeq.getAndIncrement();
        }
    }

    private final class JsonSupplierRepository implements SupplierRepository {
        @Override
        public Supplier save(Supplier supplier) {
            synchronized (lock) {
                Supplier stored = supplier.copy();
                if (stored.getId() <= 0) {
                    stored.setId(nextId());
                } else {
                    supplierSeq.updateAndGet(current -> Math.max(current, stored.getId() + 1));
                }
                snapshot.getSuppliers().removeIf(s -> s.getId() == stored.getId());
                snapshot.getSuppliers().add(stored);
                persist();
                return stored.copy();
            }
        }

        @Override
        public Optional<Supplier> findById(long id) {
            synchronized (lock) {
                return snapshot.getSuppliers().stream()
                        .filter(s -> s.getId() == id)
                        .findFirst()
                        .map(Supplier::copy);
            }
        }

        @Override
        public Optional<Supplier> findByName(String name) {
            if (name == null) {
                return Optional.empty();
            }
            synchronized (lock) {
                return snapshot.getSuppliers().stream()
                        .filter(s -> name.equalsIgnoreCase(s.getName()))
                        .findFirst()
                        .map(Supplier::copy);
            }
        }

        @Override
        public List<Supplier> findAll() {
            synchronized (lock) {
                return snapshot.getSuppliers().stream()
                        .sorted(Comparator.comparingLong(Supplier::getId))
                        .map(Supplier::copy)
                        .toList();
            }
        }

        @Override
        public boolean delete(long id) {
            synchronized (lock) {
                boolean removed = snapshot.getSuppliers().removeIf(s -> s.getId() == id);
                if (removed) {
                    persist();
                }
                return removed;
            }
        }

        @Override
        public long nextId() {
            return supplierSeq.getAndIncrement();
        }
    }

    private final class JsonMovementRepository implements MovementRepository {
        @Override
        public StockMovement save(StockMovement movement) {
            synchronized (lock) {
                StockMovement stored = movement.copy();
                if (stored.getId() <= 0) {
                    stored.setId(nextId());
                } else {
                    movementSeq.updateAndGet(current -> Math.max(current, stored.getId() + 1));
                }
                snapshot.getMovements().removeIf(m -> m.getId() == stored.getId());
                snapshot.getMovements().add(stored);
                persist();
                return stored.copy();
            }
        }

        @Override
        public Optional<StockMovement> findById(long id) {
            synchronized (lock) {
                return snapshot.getMovements().stream()
                        .filter(m -> m.getId() == id)
                        .findFirst()
                        .map(StockMovement::copy);
            }
        }

        @Override
        public List<StockMovement> findAll() {
            synchronized (lock) {
                return sorted(snapshot.getMovements());
            }
        }

        @Override
        public List<StockMovement> findByProductId(long productId) {
            synchronized (lock) {
                return sorted(
                        snapshot.getMovements().stream()
                                .filter(m -> m.getProductId() == productId)
                                .toList());
            }
        }

        @Override
        public List<StockMovement> findByProductAndRange(long productId, Instant from, Instant to) {
            synchronized (lock) {
                return sorted(
                        snapshot.getMovements().stream()
                                .filter(m -> m.getProductId() == productId)
                                .filter(m -> from == null || !m.getTimestamp().isBefore(from))
                                .filter(m -> to == null || !m.getTimestamp().isAfter(to))
                                .toList());
            }
        }

        @Override
        public List<StockMovement> findByType(MovementType type) {
            synchronized (lock) {
                return sorted(
                        snapshot.getMovements().stream().filter(m -> m.getType() == type).toList());
            }
        }

        @Override
        public long nextId() {
            return movementSeq.getAndIncrement();
        }

        private List<StockMovement> sorted(List<StockMovement> source) {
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

    private final class JsonAlertRepository implements AlertRepository {
        @Override
        public Alert save(Alert alert) {
            synchronized (lock) {
                Alert stored = alert.copy();
                if (stored.getId() <= 0) {
                    stored.setId(nextId());
                } else {
                    alertSeq.updateAndGet(current -> Math.max(current, stored.getId() + 1));
                }
                snapshot.getAlerts().removeIf(a -> a.getId() == stored.getId());
                snapshot.getAlerts().add(stored);
                persist();
                return stored.copy();
            }
        }

        @Override
        public Optional<Alert> findById(long id) {
            synchronized (lock) {
                return snapshot.getAlerts().stream()
                        .filter(a -> a.getId() == id)
                        .findFirst()
                        .map(Alert::copy);
            }
        }

        @Override
        public List<Alert> findAll() {
            synchronized (lock) {
                return snapshot.getAlerts().stream()
                        .sorted(
                                Comparator.comparing(Alert::getCreatedAt)
                                        .thenComparingLong(Alert::getId))
                        .map(Alert::copy)
                        .toList();
            }
        }

        @Override
        public List<Alert> findOpenByProductAndType(long productId, AlertType type) {
            synchronized (lock) {
                return snapshot.getAlerts().stream()
                        .filter(a -> a.getProductId() == productId)
                        .filter(a -> a.getType() == type)
                        .filter(a -> !a.isAcknowledged())
                        .sorted(Comparator.comparingLong(Alert::getId))
                        .map(Alert::copy)
                        .toList();
            }
        }

        @Override
        public long nextId() {
            return alertSeq.getAndIncrement();
        }
    }
}
