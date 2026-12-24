package com.example.inventory.io;

import com.example.inventory.model.Category;
import com.example.inventory.model.MovementType;
import com.example.inventory.model.Product;
import com.example.inventory.model.StockMovement;
import com.example.inventory.model.Supplier;
import com.example.inventory.model.ValidationException;
import com.example.inventory.repository.InventoryStore;
import com.example.inventory.service.CatalogService;
import com.example.inventory.service.InventoryService;
import com.example.inventory.util.JsonMapper;
import com.example.inventory.util.Money;
import com.fasterxml.jackson.core.type.TypeReference;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** CSV and JSON import/export with per-row validation and dry-run support. */
public final class ImportExportService {

    private static final List<String> PRODUCT_HEADERS =
            List.of(
                    "sku",
                    "name",
                    "description",
                    "category",
                    "supplier",
                    "unitPrice",
                    "costPrice",
                    "quantityOnHand",
                    "reorderPoint",
                    "reorderQuantity",
                    "maxStock",
                    "unitOfMeasure",
                    "barcode",
                    "location",
                    "active");

    private static final List<String> SUPPLIER_HEADERS =
            List.of("name", "contactName", "email", "phone", "leadTimeDays", "active");

    private static final List<String> MOVEMENT_HEADERS =
            List.of(
                    "sku",
                    "type",
                    "quantity",
                    "quantityAfter",
                    "location",
                    "reason",
                    "reference",
                    "actor",
                    "timestamp");

    private final InventoryStore store;
    private final InventoryService inventory;
    private final CatalogService catalog;

    public ImportExportService(
            InventoryStore store, InventoryService inventory, CatalogService catalog) {
        this.store = store;
        this.inventory = inventory;
        this.catalog = catalog;
    }

    public String exportProductsCsv() {
        List<List<String>> rows = new ArrayList<>();
        for (Product product : store.products().findAll()) {
            rows.add(
                    List.of(
                            n(product.getSku()),
                            n(product.getName()),
                            n(product.getDescription()),
                            categoryName(product.getCategoryId()),
                            supplierName(product.getSupplierId()),
                            product.getUnitPrice().toPlainString(),
                            product.getCostPrice().toPlainString(),
                            Integer.toString(product.getQuantityOnHand()),
                            Integer.toString(product.getReorderPoint()),
                            Integer.toString(product.getReorderQuantity()),
                            product.getMaxStock() == null ? "" : product.getMaxStock().toString(),
                            n(product.getUnitOfMeasure()),
                            n(product.getBarcode()),
                            n(product.getLocation()),
                            Boolean.toString(product.isActive())));
        }
        return CsvSupport.write(PRODUCT_HEADERS, rows);
    }

    public String exportSuppliersCsv() {
        List<List<String>> rows = new ArrayList<>();
        for (Supplier supplier : store.suppliers().findAll()) {
            rows.add(
                    List.of(
                            n(supplier.getName()),
                            n(supplier.getContactName()),
                            n(supplier.getEmail()),
                            n(supplier.getPhone()),
                            Integer.toString(supplier.getLeadTimeDays()),
                            Boolean.toString(supplier.isActive())));
        }
        return CsvSupport.write(SUPPLIER_HEADERS, rows);
    }

    public String exportMovementsCsv() {
        List<List<String>> rows = new ArrayList<>();
        for (StockMovement movement : store.movements().findAll()) {
            rows.add(
                    List.of(
                            n(movement.getSku()),
                            movement.getType().name(),
                            Integer.toString(movement.getQuantity()),
                            Integer.toString(movement.getQuantityAfter()),
                            n(movement.getLocation()),
                            n(movement.getReason()),
                            n(movement.getReference()),
                            n(movement.getActor()),
                            movement.getTimestamp() == null
                                    ? ""
                                    : movement.getTimestamp().toString()));
        }
        return CsvSupport.write(MOVEMENT_HEADERS, rows);
    }

    public String exportProductsJson() {
        return writeJson(store.products().findAll());
    }

    public String exportSuppliersJson() {
        return writeJson(store.suppliers().findAll());
    }

    public String exportMovementsJson() {
        return writeJson(store.movements().findAll());
    }

    public String exportCategoriesJson() {
        return writeJson(store.categories().findAll());
    }

    public ImportResult importProductsCsv(String csv, boolean dryRun) {
        List<List<String>> rows = CsvSupport.parse(csv);
        if (rows.isEmpty()) {
            return new ImportResult(
                    0, 0, 0, dryRun, List.of(new ImportResult.RowError(1, "Empty file")));
        }
        Map<String, Integer> index = headerIndex(rows.get(0));
        List<ImportResult.RowError> errors = new ArrayList<>();
        int created = 0;
        int updated = 0;
        for (int i = 1; i < rows.size(); i++) {
            int rowNumber = i + 1;
            try {
                Map<String, String> values = rowMap(index, rows.get(i));
                upsertProduct(values, dryRun);
                String sku = values.getOrDefault("sku", "").trim().toUpperCase(Locale.ROOT);
                if (store.products().findBySku(sku).isPresent() && !dryRun) {
                    // counted below after mutation; for dry-run inspect current store
                }
                if (dryRun) {
                    if (store.products().findBySku(sku).isPresent()) {
                        updated++;
                    } else {
                        created++;
                    }
                } else if (store.products().findBySku(sku).isPresent()) {
                    // upsert already happened; distinguish by whether it existed before is hard
                    // after
                    // save. Count as updated if version > 1 else created.
                    Product saved = store.products().findBySku(sku).orElseThrow();
                    if (saved.getVersion() <= 1 && saved.getCreatedAt() != null) {
                        created++;
                    } else {
                        updated++;
                    }
                }
            } catch (RuntimeException ex) {
                errors.add(new ImportResult.RowError(rowNumber, ex.getMessage()));
            }
        }
        return new ImportResult(created, updated, errors.size(), dryRun, errors);
    }

    public ImportResult importProductsJson(String json, boolean dryRun) {
        try {
            List<Map<String, Object>> rows =
                    JsonMapper.mapper().readValue(json, new TypeReference<>() {});
            List<List<String>> csvRows = new ArrayList<>();
            for (Map<String, Object> row : rows) {
                List<String> values = new ArrayList<>();
                for (String header : PRODUCT_HEADERS) {
                    Object value = first(row, header, camelToAlt(header));
                    values.add(value == null ? "" : String.valueOf(value));
                }
                csvRows.add(values);
            }
            return importProductsCsv(CsvSupport.write(PRODUCT_HEADERS, csvRows), dryRun);
        } catch (Exception ex) {
            return new ImportResult(
                    0,
                    0,
                    0,
                    dryRun,
                    List.of(new ImportResult.RowError(1, "Invalid JSON: " + ex.getMessage())));
        }
    }

    public ImportResult importSuppliersCsv(String csv, boolean dryRun) {
        List<List<String>> rows = CsvSupport.parse(csv);
        if (rows.isEmpty()) {
            return new ImportResult(
                    0, 0, 0, dryRun, List.of(new ImportResult.RowError(1, "Empty file")));
        }
        Map<String, Integer> index = headerIndex(rows.get(0));
        List<ImportResult.RowError> errors = new ArrayList<>();
        int created = 0;
        int updated = 0;
        for (int i = 1; i < rows.size(); i++) {
            int rowNumber = i + 1;
            try {
                Map<String, String> values = rowMap(index, rows.get(i));
                String name = required(values, "name");
                int lead = parseInt(values.getOrDefault("leadTimeDays", "0"), "leadTimeDays");
                var existing = store.suppliers().findByName(name);
                if (!dryRun) {
                    if (existing.isPresent()) {
                        catalog.updateSupplier(
                                existing.get().getId(),
                                name,
                                values.get("contactName"),
                                values.get("email"),
                                values.get("phone"),
                                lead,
                                parseBoolean(values.get("active"), true));
                    } else {
                        catalog.addSupplier(
                                name,
                                values.get("contactName"),
                                values.get("email"),
                                values.get("phone"),
                                lead);
                    }
                }
                if (existing.isPresent()) {
                    updated++;
                } else {
                    created++;
                }
            } catch (RuntimeException ex) {
                errors.add(new ImportResult.RowError(rowNumber, ex.getMessage()));
            }
        }
        return new ImportResult(created, updated, errors.size(), dryRun, errors);
    }

    public ImportResult importSuppliersJson(String json, boolean dryRun) {
        try {
            List<Supplier> suppliers =
                    JsonMapper.mapper().readValue(json, new TypeReference<List<Supplier>>() {});
            StringBuilder csv = new StringBuilder(String.join(",", SUPPLIER_HEADERS)).append('\n');
            List<List<String>> rows = new ArrayList<>();
            for (Supplier supplier : suppliers) {
                rows.add(
                        List.of(
                                n(supplier.getName()),
                                n(supplier.getContactName()),
                                n(supplier.getEmail()),
                                n(supplier.getPhone()),
                                Integer.toString(supplier.getLeadTimeDays()),
                                Boolean.toString(supplier.isActive())));
            }
            csv = new StringBuilder(CsvSupport.write(SUPPLIER_HEADERS, rows));
            return importSuppliersCsv(csv.toString(), dryRun);
        } catch (Exception ex) {
            return new ImportResult(
                    0,
                    0,
                    0,
                    dryRun,
                    List.of(new ImportResult.RowError(1, "Invalid JSON: " + ex.getMessage())));
        }
    }

    public ImportResult importMovementsCsv(String csv, boolean dryRun) {
        List<List<String>> rows = CsvSupport.parse(csv);
        if (rows.isEmpty()) {
            return new ImportResult(
                    0, 0, 0, dryRun, List.of(new ImportResult.RowError(1, "Empty file")));
        }
        Map<String, Integer> index = headerIndex(rows.get(0));
        List<ImportResult.RowError> errors = new ArrayList<>();
        int created = 0;
        for (int i = 1; i < rows.size(); i++) {
            int rowNumber = i + 1;
            try {
                Map<String, String> values = rowMap(index, rows.get(i));
                String sku = required(values, "sku");
                MovementType type =
                        MovementType.valueOf(required(values, "type").toUpperCase(Locale.ROOT));
                int quantity = Math.abs(parseInt(required(values, "quantity"), "quantity"));
                String location = values.get("location");
                String reason = values.get("reason");
                String reference = values.get("reference");
                String actor = values.get("actor");
                if (!dryRun) {
                    switch (type) {
                        case RECEIVE ->
                                inventory.receive(
                                        sku, quantity, location, reason, reference, actor);
                        case ISSUE ->
                                inventory.issue(sku, quantity, location, reason, reference, actor);
                        case RETURN ->
                                inventory.returnStock(
                                        sku, quantity, location, reason, reference, actor);
                        case ADJUST ->
                                inventory.adjust(
                                        sku,
                                        parseInt(
                                                values.getOrDefault(
                                                        "quantityAfter", values.get("quantity")),
                                                "quantity"),
                                        location,
                                        reason,
                                        actor);
                        case TRANSFER ->
                                throw new ValidationException(
                                        "Transfer imports require from/to locations via the stock transfer command");
                    }
                } else {
                    inventory.requireBySkuOrId(sku);
                }
                created++;
            } catch (RuntimeException ex) {
                errors.add(new ImportResult.RowError(rowNumber, ex.getMessage()));
            }
        }
        return new ImportResult(created, 0, errors.size(), dryRun, errors);
    }

    private void upsertProduct(Map<String, String> values, boolean dryRun) {
        String sku = required(values, "sku");
        Product draft = new Product();
        draft.setSku(sku);
        draft.setName(required(values, "name"));
        draft.setDescription(values.get("description"));
        draft.setUnitPrice(parseMoney(values.get("unitPrice"), "unitPrice"));
        draft.setCostPrice(parseMoney(values.get("costPrice"), "costPrice"));
        draft.setQuantityOnHand(
                parseInt(values.getOrDefault("quantityOnHand", "0"), "quantityOnHand"));
        draft.setReorderPoint(parseInt(values.getOrDefault("reorderPoint", "0"), "reorderPoint"));
        draft.setReorderQuantity(
                parseInt(values.getOrDefault("reorderQuantity", "0"), "reorderQuantity"));
        if (values.get("maxStock") != null && !values.get("maxStock").isBlank()) {
            draft.setMaxStock(parseInt(values.get("maxStock"), "maxStock"));
        }
        draft.setUnitOfMeasure(blankTo(values.get("unitOfMeasure"), "ea"));
        draft.setBarcode(values.get("barcode"));
        draft.setLocation(blankTo(values.get("location"), "MAIN"));
        String category = values.get("category");
        if (category != null && !category.isBlank()) {
            Category found =
                    store.categories()
                            .findByName(category)
                            .orElseGet(
                                    () ->
                                            dryRun
                                                    ? dummyCategory(category)
                                                    : catalog.addCategory(category, null));
            draft.setCategoryId(found.getId() == 0 ? null : found.getId());
        }
        String supplier = values.get("supplier");
        if (supplier != null && !supplier.isBlank()) {
            Supplier found =
                    store.suppliers()
                            .findByName(supplier)
                            .orElseGet(
                                    () ->
                                            dryRun
                                                    ? dummySupplier(supplier)
                                                    : catalog.addSupplier(
                                                            supplier, null, null, null, 0));
            draft.setSupplierId(found.getId() == 0 ? null : found.getId());
        }
        var existing = store.products().findBySku(sku.trim().toUpperCase(Locale.ROOT));
        if (dryRun) {
            draft.setSku(com.example.inventory.util.Validators.normalizeSku(draft.getSku()));
            if (draft.getName() == null || draft.getName().isBlank()) {
                throw new ValidationException("Name is required");
            }
            com.example.inventory.util.Validators.requireNonNegative(
                    draft.getQuantityOnHand(), "Quantity");
            return;
        }
        if (existing.isPresent()) {
            Product current = existing.get();
            draft.setId(current.getId());
            inventory.replaceProduct(draft);
            int target =
                    parseInt(
                            values.getOrDefault(
                                    "quantityOnHand",
                                    Integer.toString(current.getQuantityOnHand())),
                            "quantityOnHand");
            if (target != current.getQuantityOnHand()) {
                inventory.adjust(
                        current.getSku(), target, current.getLocation(), "Import upsert", "import");
            }
            if ("false".equalsIgnoreCase(values.get("active"))) {
                inventory.deactivate(current.getId());
            }
        } else {
            inventory.addProduct(draft);
        }
    }

    private Map<String, Integer> headerIndex(List<String> headers) {
        Map<String, Integer> index = new LinkedHashMap<>();
        for (int i = 0; i < headers.size(); i++) {
            index.put(headers.get(i).trim(), i);
        }
        if (!index.containsKey("sku") && !index.containsKey("name")) {
            throw new ValidationException("CSV header must include sku or name");
        }
        return index;
    }

    private Map<String, String> rowMap(Map<String, Integer> index, List<String> row) {
        Map<String, String> values = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : index.entrySet()) {
            int i = entry.getValue();
            values.put(entry.getKey(), i < row.size() ? row.get(i).trim() : "");
        }
        return values;
    }

    private String required(Map<String, String> values, String key) {
        String value = values.get(key);
        if (value == null || value.isBlank()) {
            throw new ValidationException(key + " is required");
        }
        return value;
    }

    private int parseInt(String value, String field) {
        try {
            return Integer.parseInt(value.trim());
        } catch (Exception ex) {
            throw new ValidationException("Invalid integer for " + field + ": " + value);
        }
    }

    private BigDecimal parseMoney(String value, String field) {
        if (value == null || value.isBlank()) {
            return Money.zero();
        }
        try {
            return Money.of(value);
        } catch (RuntimeException ex) {
            throw new ValidationException("Invalid money for " + field + ": " + value);
        }
    }

    private boolean parseBoolean(String value, boolean fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return Boolean.parseBoolean(value);
    }

    private String categoryName(Long id) {
        if (id == null) {
            return "";
        }
        return store.categories().findById(id).map(Category::getName).orElse("");
    }

    private String supplierName(Long id) {
        if (id == null) {
            return "";
        }
        return store.suppliers().findById(id).map(Supplier::getName).orElse("");
    }

    private String writeJson(Object value) {
        try {
            return JsonMapper.mapper().writeValueAsString(value);
        } catch (Exception ex) {
            throw new ValidationException("Unable to serialize JSON: " + ex.getMessage());
        }
    }

    private static String n(String value) {
        return value == null ? "" : value;
    }

    private static String blankTo(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private static Object first(Map<String, Object> row, String... keys) {
        for (String key : keys) {
            if (row.containsKey(key) && row.get(key) != null) {
                return row.get(key);
            }
        }
        return null;
    }

    private static String camelToAlt(String header) {
        return header;
    }

    private static Category dummyCategory(String name) {
        Category category = new Category();
        category.setName(name);
        return category;
    }

    private static Supplier dummySupplier(String name) {
        Supplier supplier = new Supplier();
        supplier.setName(name);
        return supplier;
    }
}
