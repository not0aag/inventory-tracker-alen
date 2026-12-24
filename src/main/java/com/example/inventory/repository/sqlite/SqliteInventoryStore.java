package com.example.inventory.repository.sqlite;

import com.example.inventory.model.Alert;
import com.example.inventory.model.AlertSeverity;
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
import com.example.inventory.util.Money;
import com.fasterxml.jackson.core.type.TypeReference;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Default durable store backed by SQLite. */
public final class SqliteInventoryStore implements InventoryStore {

    private final Connection connection;
    private final Object lock = new Object();

    private final ProductRepository products = new SqliteProductRepository();
    private final CategoryRepository categories = new SqliteCategoryRepository();
    private final SupplierRepository suppliers = new SqliteSupplierRepository();
    private final MovementRepository movements = new SqliteMovementRepository();
    private final AlertRepository alerts = new SqliteAlertRepository();

    public SqliteInventoryStore(Path dbFile) {
        try {
            if (dbFile.getParent() != null) {
                Files.createDirectories(dbFile.getParent());
            }
            this.connection = DriverManager.getConnection("jdbc:sqlite:" + dbFile.toAbsolutePath());
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA foreign_keys = ON");
                statement.execute("PRAGMA journal_mode = WAL");
            }
            SchemaMigrator.migrate(connection);
        } catch (Exception ex) {
            throw new DomainException("Unable to open SQLite store " + dbFile, ex);
        }
    }

    public SqliteInventoryStore(String jdbcUrl) {
        try {
            this.connection = DriverManager.getConnection(jdbcUrl);
            SchemaMigrator.migrate(connection);
        } catch (SQLException ex) {
            throw new DomainException("Unable to open SQLite store " + jdbcUrl, ex);
        }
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
        return "sqlite";
    }

    @Override
    public void flush() {
        // SQLite commits each statement in auto-commit mode.
    }

    @Override
    public void close() {
        synchronized (lock) {
            try {
                connection.close();
            } catch (SQLException ex) {
                throw new DomainException("Unable to close SQLite store", ex);
            }
        }
    }

    private long insertAndId(PreparedStatement ps) throws SQLException {
        ps.executeUpdate();
        try (Statement statement = connection.createStatement();
                ResultSet rs = statement.executeQuery("SELECT last_insert_rowid()")) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        String value = rs.getString(column);
        return value == null ? null : Instant.parse(value);
    }

    private static void setInstant(PreparedStatement ps, int index, Instant instant)
            throws SQLException {
        if (instant == null) {
            ps.setNull(index, Types.VARCHAR);
        } else {
            ps.setString(index, instant.toString());
        }
    }

    private static void setLong(PreparedStatement ps, int index, Long value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.INTEGER);
        } else {
            ps.setLong(index, value);
        }
    }

    private final class SqliteProductRepository implements ProductRepository {
        @Override
        public Product save(Product product) {
            synchronized (lock) {
                try {
                    Product stored = product.copy();
                    if (stored.getId() <= 0) {
                        stored.setId(nextId());
                    }
                    String sql =
                            """
                            INSERT INTO products(
                              id, sku, name, description, category_id, supplier_id, unit_price, cost_price,
                              quantity_on_hand, reorder_point, reorder_quantity, max_stock, unit_of_measure,
                              barcode, location, stock_by_location, active, version, created_at, updated_at)
                            VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                            ON CONFLICT(id) DO UPDATE SET
                              sku=excluded.sku, name=excluded.name, description=excluded.description,
                              category_id=excluded.category_id, supplier_id=excluded.supplier_id,
                              unit_price=excluded.unit_price, cost_price=excluded.cost_price,
                              quantity_on_hand=excluded.quantity_on_hand, reorder_point=excluded.reorder_point,
                              reorder_quantity=excluded.reorder_quantity, max_stock=excluded.max_stock,
                              unit_of_measure=excluded.unit_of_measure, barcode=excluded.barcode,
                              location=excluded.location, stock_by_location=excluded.stock_by_location,
                              active=excluded.active, version=excluded.version, updated_at=excluded.updated_at
                            """;
                    try (PreparedStatement ps = connection.prepareStatement(sql)) {
                        ps.setLong(1, stored.getId());
                        ps.setString(2, stored.getSku());
                        ps.setString(3, stored.getName());
                        ps.setString(4, stored.getDescription());
                        setLong(ps, 5, stored.getCategoryId());
                        setLong(ps, 6, stored.getSupplierId());
                        ps.setString(7, Money.of(stored.getUnitPrice()).toPlainString());
                        ps.setString(8, Money.of(stored.getCostPrice()).toPlainString());
                        ps.setInt(9, stored.getQuantityOnHand());
                        ps.setInt(10, stored.getReorderPoint());
                        ps.setInt(11, stored.getReorderQuantity());
                        if (stored.getMaxStock() == null) {
                            ps.setNull(12, Types.INTEGER);
                        } else {
                            ps.setInt(12, stored.getMaxStock());
                        }
                        ps.setString(13, stored.getUnitOfMeasure());
                        ps.setString(14, stored.getBarcode());
                        ps.setString(15, stored.getLocation());
                        ps.setString(
                                16,
                                JsonMapper.mapper()
                                        .writeValueAsString(stored.getStockByLocation()));
                        ps.setInt(17, stored.isActive() ? 1 : 0);
                        ps.setLong(18, stored.getVersion());
                        setInstant(ps, 19, stored.getCreatedAt());
                        setInstant(ps, 20, stored.getUpdatedAt());
                        ps.executeUpdate();
                    }
                    return stored.copy();
                } catch (Exception ex) {
                    throw new DomainException("Failed to save product", ex);
                }
            }
        }

        @Override
        public Optional<Product> findById(long id) {
            synchronized (lock) {
                return queryOne("SELECT * FROM products WHERE id = ?", ps -> ps.setLong(1, id));
            }
        }

        @Override
        public Optional<Product> findBySku(String sku) {
            if (sku == null) {
                return Optional.empty();
            }
            synchronized (lock) {
                return queryOne(
                        "SELECT * FROM products WHERE sku = ?",
                        ps -> ps.setString(1, sku.toUpperCase(Locale.ROOT)));
            }
        }

        @Override
        public List<Product> findAll() {
            synchronized (lock) {
                List<Product> products = new ArrayList<>();
                try (PreparedStatement ps =
                                connection.prepareStatement("SELECT * FROM products ORDER BY id");
                        ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        products.add(mapProduct(rs));
                    }
                    return products;
                } catch (SQLException ex) {
                    throw new DomainException("Failed to list products", ex);
                }
            }
        }

        @Override
        public boolean delete(long id) {
            synchronized (lock) {
                try (PreparedStatement ps =
                        connection.prepareStatement("DELETE FROM products WHERE id = ?")) {
                    ps.setLong(1, id);
                    return ps.executeUpdate() > 0;
                } catch (SQLException ex) {
                    throw new DomainException("Failed to delete product", ex);
                }
            }
        }

        @Override
        public long nextId() {
            synchronized (lock) {
                try (Statement statement = connection.createStatement();
                        ResultSet rs =
                                statement.executeQuery(
                                        "SELECT COALESCE(MAX(id), 0) + 1 FROM products")) {
                    rs.next();
                    return rs.getLong(1);
                } catch (SQLException ex) {
                    throw new DomainException("Failed to allocate product id", ex);
                }
            }
        }

        private Optional<Product> queryOne(String sql, SqlBinder binder) {
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                binder.bind(ps);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return Optional.of(mapProduct(rs));
                    }
                    return Optional.empty();
                }
            } catch (SQLException ex) {
                throw new DomainException("Failed to load product", ex);
            }
        }

        private Product mapProduct(ResultSet rs) throws SQLException {
            Product product = new Product();
            product.setId(rs.getLong("id"));
            product.setSku(rs.getString("sku"));
            product.setName(rs.getString("name"));
            product.setDescription(rs.getString("description"));
            long categoryId = rs.getLong("category_id");
            product.setCategoryId(rs.wasNull() ? null : categoryId);
            long supplierId = rs.getLong("supplier_id");
            product.setSupplierId(rs.wasNull() ? null : supplierId);
            product.setUnitPrice(new BigDecimal(rs.getString("unit_price")));
            product.setCostPrice(new BigDecimal(rs.getString("cost_price")));
            product.setQuantityOnHand(rs.getInt("quantity_on_hand"));
            product.setReorderPoint(rs.getInt("reorder_point"));
            product.setReorderQuantity(rs.getInt("reorder_quantity"));
            int maxStock = rs.getInt("max_stock");
            product.setMaxStock(rs.wasNull() ? null : maxStock);
            product.setUnitOfMeasure(rs.getString("unit_of_measure"));
            product.setBarcode(rs.getString("barcode"));
            product.setLocation(rs.getString("location"));
            product.setStockByLocation(readStockMap(rs.getString("stock_by_location")));
            product.setActive(rs.getInt("active") == 1);
            product.setVersion(rs.getLong("version"));
            product.setCreatedAt(instant(rs, "created_at"));
            product.setUpdatedAt(instant(rs, "updated_at"));
            return product;
        }

        private Map<String, Integer> readStockMap(String json) {
            try {
                if (json == null || json.isBlank()) {
                    return new LinkedHashMap<>();
                }
                return JsonMapper.mapper()
                        .readValue(json, new TypeReference<LinkedHashMap<String, Integer>>() {});
            } catch (Exception ex) {
                throw new DomainException("Invalid stock_by_location JSON", ex);
            }
        }
    }

    private final class SqliteCategoryRepository implements CategoryRepository {
        @Override
        public Category save(Category category) {
            synchronized (lock) {
                try {
                    Category stored = category.copy();
                    if (stored.getId() <= 0) {
                        stored.setId(nextId());
                    }
                    String sql =
                            """
                            INSERT INTO categories(id, name, description, created_at, updated_at)
                            VALUES (?,?,?,?,?)
                            ON CONFLICT(id) DO UPDATE SET
                              name=excluded.name, description=excluded.description, updated_at=excluded.updated_at
                            """;
                    try (PreparedStatement ps = connection.prepareStatement(sql)) {
                        ps.setLong(1, stored.getId());
                        ps.setString(2, stored.getName());
                        ps.setString(3, stored.getDescription());
                        setInstant(ps, 4, stored.getCreatedAt());
                        setInstant(ps, 5, stored.getUpdatedAt());
                        ps.executeUpdate();
                    }
                    return stored.copy();
                } catch (SQLException ex) {
                    throw new DomainException("Failed to save category", ex);
                }
            }
        }

        @Override
        public Optional<Category> findById(long id) {
            synchronized (lock) {
                return queryCategory(
                        "SELECT * FROM categories WHERE id = ?", ps -> ps.setLong(1, id));
            }
        }

        @Override
        public Optional<Category> findByName(String name) {
            if (name == null) {
                return Optional.empty();
            }
            synchronized (lock) {
                return queryCategory(
                        "SELECT * FROM categories WHERE lower(name) = lower(?)",
                        ps -> ps.setString(1, name));
            }
        }

        @Override
        public List<Category> findAll() {
            synchronized (lock) {
                List<Category> list = new ArrayList<>();
                try (PreparedStatement ps =
                                connection.prepareStatement(
                                        "SELECT * FROM categories ORDER BY id");
                        ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(mapCategory(rs));
                    }
                    return list;
                } catch (SQLException ex) {
                    throw new DomainException("Failed to list categories", ex);
                }
            }
        }

        @Override
        public boolean delete(long id) {
            synchronized (lock) {
                try (PreparedStatement ps =
                        connection.prepareStatement("DELETE FROM categories WHERE id = ?")) {
                    ps.setLong(1, id);
                    return ps.executeUpdate() > 0;
                } catch (SQLException ex) {
                    throw new DomainException("Failed to delete category", ex);
                }
            }
        }

        @Override
        public long nextId() {
            synchronized (lock) {
                try (Statement statement = connection.createStatement();
                        ResultSet rs =
                                statement.executeQuery(
                                        "SELECT COALESCE(MAX(id), 0) + 1 FROM categories")) {
                    rs.next();
                    return rs.getLong(1);
                } catch (SQLException ex) {
                    throw new DomainException("Failed to allocate category id", ex);
                }
            }
        }

        private Optional<Category> queryCategory(String sql, SqlBinder binder) {
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                binder.bind(ps);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapCategory(rs)) : Optional.empty();
                }
            } catch (SQLException ex) {
                throw new DomainException("Failed to load category", ex);
            }
        }

        private Category mapCategory(ResultSet rs) throws SQLException {
            return new Category(
                    rs.getLong("id"),
                    rs.getString("name"),
                    rs.getString("description"),
                    instant(rs, "created_at"),
                    instant(rs, "updated_at"));
        }
    }

    private final class SqliteSupplierRepository implements SupplierRepository {
        @Override
        public Supplier save(Supplier supplier) {
            synchronized (lock) {
                try {
                    Supplier stored = supplier.copy();
                    if (stored.getId() <= 0) {
                        stored.setId(nextId());
                    }
                    String sql =
                            """
                            INSERT INTO suppliers(
                              id, name, contact_name, email, phone, lead_time_days, active, created_at, updated_at)
                            VALUES (?,?,?,?,?,?,?,?,?)
                            ON CONFLICT(id) DO UPDATE SET
                              name=excluded.name, contact_name=excluded.contact_name, email=excluded.email,
                              phone=excluded.phone, lead_time_days=excluded.lead_time_days,
                              active=excluded.active, updated_at=excluded.updated_at
                            """;
                    try (PreparedStatement ps = connection.prepareStatement(sql)) {
                        ps.setLong(1, stored.getId());
                        ps.setString(2, stored.getName());
                        ps.setString(3, stored.getContactName());
                        ps.setString(4, stored.getEmail());
                        ps.setString(5, stored.getPhone());
                        ps.setInt(6, stored.getLeadTimeDays());
                        ps.setInt(7, stored.isActive() ? 1 : 0);
                        setInstant(ps, 8, stored.getCreatedAt());
                        setInstant(ps, 9, stored.getUpdatedAt());
                        ps.executeUpdate();
                    }
                    return stored.copy();
                } catch (SQLException ex) {
                    throw new DomainException("Failed to save supplier", ex);
                }
            }
        }

        @Override
        public Optional<Supplier> findById(long id) {
            synchronized (lock) {
                return querySupplier(
                        "SELECT * FROM suppliers WHERE id = ?", ps -> ps.setLong(1, id));
            }
        }

        @Override
        public Optional<Supplier> findByName(String name) {
            if (name == null) {
                return Optional.empty();
            }
            synchronized (lock) {
                return querySupplier(
                        "SELECT * FROM suppliers WHERE lower(name) = lower(?)",
                        ps -> ps.setString(1, name));
            }
        }

        @Override
        public List<Supplier> findAll() {
            synchronized (lock) {
                List<Supplier> list = new ArrayList<>();
                try (PreparedStatement ps =
                                connection.prepareStatement("SELECT * FROM suppliers ORDER BY id");
                        ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(mapSupplier(rs));
                    }
                    return list;
                } catch (SQLException ex) {
                    throw new DomainException("Failed to list suppliers", ex);
                }
            }
        }

        @Override
        public boolean delete(long id) {
            synchronized (lock) {
                try (PreparedStatement ps =
                        connection.prepareStatement("DELETE FROM suppliers WHERE id = ?")) {
                    ps.setLong(1, id);
                    return ps.executeUpdate() > 0;
                } catch (SQLException ex) {
                    throw new DomainException("Failed to delete supplier", ex);
                }
            }
        }

        @Override
        public long nextId() {
            synchronized (lock) {
                try (Statement statement = connection.createStatement();
                        ResultSet rs =
                                statement.executeQuery(
                                        "SELECT COALESCE(MAX(id), 0) + 1 FROM suppliers")) {
                    rs.next();
                    return rs.getLong(1);
                } catch (SQLException ex) {
                    throw new DomainException("Failed to allocate supplier id", ex);
                }
            }
        }

        private Optional<Supplier> querySupplier(String sql, SqlBinder binder) {
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                binder.bind(ps);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapSupplier(rs)) : Optional.empty();
                }
            } catch (SQLException ex) {
                throw new DomainException("Failed to load supplier", ex);
            }
        }

        private Supplier mapSupplier(ResultSet rs) throws SQLException {
            Supplier supplier = new Supplier();
            supplier.setId(rs.getLong("id"));
            supplier.setName(rs.getString("name"));
            supplier.setContactName(rs.getString("contact_name"));
            supplier.setEmail(rs.getString("email"));
            supplier.setPhone(rs.getString("phone"));
            supplier.setLeadTimeDays(rs.getInt("lead_time_days"));
            supplier.setActive(rs.getInt("active") == 1);
            supplier.setCreatedAt(instant(rs, "created_at"));
            supplier.setUpdatedAt(instant(rs, "updated_at"));
            return supplier;
        }
    }

    private final class SqliteMovementRepository implements MovementRepository {
        @Override
        public StockMovement save(StockMovement movement) {
            synchronized (lock) {
                try {
                    StockMovement stored = movement.copy();
                    boolean insert = stored.getId() <= 0;
                    if (insert) {
                        stored.setId(nextId());
                    }
                    String sql =
                            """
                            INSERT INTO stock_movements(
                              id, product_id, sku, type, quantity, quantity_after, location, from_location,
                              to_location, reason, reference, actor, timestamp)
                            VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)
                            ON CONFLICT(id) DO UPDATE SET
                              reason=excluded.reason, reference=excluded.reference
                            """;
                    try (PreparedStatement ps = connection.prepareStatement(sql)) {
                        ps.setLong(1, stored.getId());
                        ps.setLong(2, stored.getProductId());
                        ps.setString(3, stored.getSku());
                        ps.setString(4, stored.getType().name());
                        ps.setInt(5, stored.getQuantity());
                        ps.setInt(6, stored.getQuantityAfter());
                        ps.setString(7, stored.getLocation());
                        ps.setString(8, stored.getFromLocation());
                        ps.setString(9, stored.getToLocation());
                        ps.setString(10, stored.getReason());
                        ps.setString(11, stored.getReference());
                        ps.setString(12, stored.getActor());
                        setInstant(ps, 13, stored.getTimestamp());
                        ps.executeUpdate();
                    }
                    return stored.copy();
                } catch (SQLException ex) {
                    throw new DomainException("Failed to save movement", ex);
                }
            }
        }

        @Override
        public Optional<StockMovement> findById(long id) {
            synchronized (lock) {
                List<StockMovement> found =
                        query(
                                "SELECT * FROM stock_movements WHERE id = ?",
                                ps -> ps.setLong(1, id));
                return found.isEmpty() ? Optional.empty() : Optional.of(found.get(0));
            }
        }

        @Override
        public List<StockMovement> findAll() {
            synchronized (lock) {
                return query("SELECT * FROM stock_movements ORDER BY timestamp, id", ps -> {});
            }
        }

        @Override
        public List<StockMovement> findByProductId(long productId) {
            synchronized (lock) {
                return query(
                        "SELECT * FROM stock_movements WHERE product_id = ? ORDER BY timestamp, id",
                        ps -> ps.setLong(1, productId));
            }
        }

        @Override
        public List<StockMovement> findByProductAndRange(long productId, Instant from, Instant to) {
            return findByProductId(productId).stream()
                    .filter(m -> from == null || !m.getTimestamp().isBefore(from))
                    .filter(m -> to == null || !m.getTimestamp().isAfter(to))
                    .toList();
        }

        @Override
        public List<StockMovement> findByType(MovementType type) {
            synchronized (lock) {
                return query(
                        "SELECT * FROM stock_movements WHERE type = ? ORDER BY timestamp, id",
                        ps -> ps.setString(1, type.name()));
            }
        }

        @Override
        public long nextId() {
            synchronized (lock) {
                try (Statement statement = connection.createStatement();
                        ResultSet rs =
                                statement.executeQuery(
                                        "SELECT COALESCE(MAX(id), 0) + 1 FROM stock_movements")) {
                    rs.next();
                    return rs.getLong(1);
                } catch (SQLException ex) {
                    throw new DomainException("Failed to allocate movement id", ex);
                }
            }
        }

        private List<StockMovement> query(String sql, SqlBinder binder) {
            List<StockMovement> list = new ArrayList<>();
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                binder.bind(ps);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(mapMovement(rs));
                    }
                }
                return list;
            } catch (SQLException ex) {
                throw new DomainException("Failed to query movements", ex);
            }
        }

        private StockMovement mapMovement(ResultSet rs) throws SQLException {
            StockMovement movement = new StockMovement();
            movement.setId(rs.getLong("id"));
            movement.setProductId(rs.getLong("product_id"));
            movement.setSku(rs.getString("sku"));
            movement.setType(MovementType.valueOf(rs.getString("type")));
            movement.setQuantity(rs.getInt("quantity"));
            movement.setQuantityAfter(rs.getInt("quantity_after"));
            movement.setLocation(rs.getString("location"));
            movement.setFromLocation(rs.getString("from_location"));
            movement.setToLocation(rs.getString("to_location"));
            movement.setReason(rs.getString("reason"));
            movement.setReference(rs.getString("reference"));
            movement.setActor(rs.getString("actor"));
            movement.setTimestamp(instant(rs, "timestamp"));
            return movement;
        }
    }

    private final class SqliteAlertRepository implements AlertRepository {
        @Override
        public Alert save(Alert alert) {
            synchronized (lock) {
                try {
                    Alert stored = alert.copy();
                    if (stored.getId() <= 0) {
                        stored.setId(nextId());
                    }
                    String sql =
                            """
                            INSERT INTO alerts(
                              id, type, severity, product_id, sku, message, suggested_reorder_quantity,
                              acknowledged, snoozed_until, created_at, acknowledged_at)
                            VALUES (?,?,?,?,?,?,?,?,?,?,?)
                            ON CONFLICT(id) DO UPDATE SET
                              message=excluded.message,
                              suggested_reorder_quantity=excluded.suggested_reorder_quantity,
                              acknowledged=excluded.acknowledged,
                              snoozed_until=excluded.snoozed_until,
                              acknowledged_at=excluded.acknowledged_at
                            """;
                    try (PreparedStatement ps = connection.prepareStatement(sql)) {
                        ps.setLong(1, stored.getId());
                        ps.setString(2, stored.getType().name());
                        ps.setString(3, stored.getSeverity().name());
                        ps.setLong(4, stored.getProductId());
                        ps.setString(5, stored.getSku());
                        ps.setString(6, stored.getMessage());
                        ps.setInt(7, stored.getSuggestedReorderQuantity());
                        ps.setInt(8, stored.isAcknowledged() ? 1 : 0);
                        setInstant(ps, 9, stored.getSnoozedUntil());
                        setInstant(ps, 10, stored.getCreatedAt());
                        setInstant(ps, 11, stored.getAcknowledgedAt());
                        ps.executeUpdate();
                    }
                    return stored.copy();
                } catch (SQLException ex) {
                    throw new DomainException("Failed to save alert", ex);
                }
            }
        }

        @Override
        public Optional<Alert> findById(long id) {
            synchronized (lock) {
                List<Alert> found =
                        query("SELECT * FROM alerts WHERE id = ?", ps -> ps.setLong(1, id));
                return found.isEmpty() ? Optional.empty() : Optional.of(found.get(0));
            }
        }

        @Override
        public List<Alert> findAll() {
            synchronized (lock) {
                return query("SELECT * FROM alerts ORDER BY created_at, id", ps -> {});
            }
        }

        @Override
        public List<Alert> findOpenByProductAndType(long productId, AlertType type) {
            synchronized (lock) {
                return query(
                        """
                        SELECT * FROM alerts
                        WHERE product_id = ? AND type = ? AND acknowledged = 0
                        ORDER BY id
                        """,
                        ps -> {
                            ps.setLong(1, productId);
                            ps.setString(2, type.name());
                        });
            }
        }

        @Override
        public long nextId() {
            synchronized (lock) {
                try (Statement statement = connection.createStatement();
                        ResultSet rs =
                                statement.executeQuery(
                                        "SELECT COALESCE(MAX(id), 0) + 1 FROM alerts")) {
                    rs.next();
                    return rs.getLong(1);
                } catch (SQLException ex) {
                    throw new DomainException("Failed to allocate alert id", ex);
                }
            }
        }

        private List<Alert> query(String sql, SqlBinder binder) {
            List<Alert> list = new ArrayList<>();
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                binder.bind(ps);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(mapAlert(rs));
                    }
                }
                return list;
            } catch (SQLException ex) {
                throw new DomainException("Failed to query alerts", ex);
            }
        }

        private Alert mapAlert(ResultSet rs) throws SQLException {
            Alert alert = new Alert();
            alert.setId(rs.getLong("id"));
            alert.setType(AlertType.valueOf(rs.getString("type")));
            alert.setSeverity(AlertSeverity.valueOf(rs.getString("severity")));
            alert.setProductId(rs.getLong("product_id"));
            alert.setSku(rs.getString("sku"));
            alert.setMessage(rs.getString("message"));
            alert.setSuggestedReorderQuantity(rs.getInt("suggested_reorder_quantity"));
            alert.setAcknowledged(rs.getInt("acknowledged") == 1);
            alert.setSnoozedUntil(instant(rs, "snoozed_until"));
            alert.setCreatedAt(instant(rs, "created_at"));
            alert.setAcknowledgedAt(instant(rs, "acknowledged_at"));
            return alert;
        }
    }

    @FunctionalInterface
    private interface SqlBinder {
        void bind(PreparedStatement ps) throws SQLException;
    }
}
