package com.example.inventory.service;

import com.example.inventory.model.Category;
import com.example.inventory.model.Product;
import com.example.inventory.model.Supplier;
import com.example.inventory.repository.InventoryStore;
import com.example.inventory.util.Money;
import java.time.Clock;
import java.time.Duration;

/** Loads a realistic demo catalog so the CLI and dashboard look alive on first run. */
public final class SeedService {

    private final InventoryStore store;
    private final CatalogService catalog;
    private final InventoryService inventory;
    private final Clock clock;

    public SeedService(
            InventoryStore store, CatalogService catalog, InventoryService inventory, Clock clock) {
        this.store = store;
        this.catalog = catalog;
        this.inventory = inventory;
        this.clock = clock;
    }

    public boolean isEmpty() {
        return store.products().findAll().isEmpty();
    }

    public int seedDemoData() {
        if (!isEmpty()) {
            return 0;
        }
        Category electronics = catalog.addCategory("Electronics", "Devices, cables, and power");
        Category office = catalog.addCategory("Office", "Workplace consumables");
        Category warehouse = catalog.addCategory("Warehouse", "Packing and handling supplies");
        Category safety = catalog.addCategory("Safety", "Protective equipment");

        Supplier northwind =
                catalog.addSupplier(
                        "Northwind Components",
                        "Priya Shah",
                        "priya@northwind.example",
                        "555-0101",
                        5);
        Supplier paperco =
                catalog.addSupplier(
                        "Paper & Co", "Luis Ortega", "luis@paperco.example", "555-0144", 3);
        Supplier packright =
                catalog.addSupplier(
                        "PackRight Ltd", "Mei Chen", "mei@packright.example", "555-0199", 7);
        Supplier guardline =
                catalog.addSupplier(
                        "GuardLine Safety", "Omar Haddad", "omar@guardline.example", "555-0177", 4);

        add(
                "USB-C-2M",
                "USB-C Cable 2m",
                "Braided charging cable",
                electronics,
                northwind,
                "12.99",
                "4.10",
                48,
                12,
                24,
                120,
                "MAIN");
        add(
                "HDMI-2.1",
                "HDMI 2.1 Cable",
                "8K certified cable",
                electronics,
                northwind,
                "18.50",
                "6.40",
                8,
                10,
                20,
                80,
                "MAIN");
        add(
                "PWR-65W",
                "65W USB-C Charger",
                "GaN wall charger",
                electronics,
                northwind,
                "39.00",
                "16.25",
                0,
                6,
                12,
                40,
                "MAIN");
        add(
                "MOUSE-WL",
                "Wireless Mouse",
                "Silent click mouse",
                electronics,
                northwind,
                "24.00",
                "9.80",
                22,
                8,
                16,
                60,
                "EAST");
        add(
                "KB-MECH",
                "Mechanical Keyboard",
                "Hot-swap keyboard",
                electronics,
                northwind,
                "89.00",
                "41.00",
                5,
                4,
                8,
                20,
                "EAST");

        add(
                "PAPER-A4",
                "A4 Copy Paper",
                "500-sheet ream",
                office,
                paperco,
                "6.49",
                "2.75",
                140,
                40,
                80,
                400,
                "MAIN");
        add(
                "PEN-BLUE",
                "Blue Ballpoint Pen",
                "Box of 12",
                office,
                paperco,
                "4.20",
                "1.15",
                18,
                20,
                40,
                200,
                "MAIN");
        add(
                "NOTE-A5",
                "A5 Notebook",
                "Dotted hardcover",
                office,
                paperco,
                "7.95",
                "2.40",
                9,
                10,
                24,
                80,
                "MAIN");
        add(
                "STAPLER",
                "Desktop Stapler",
                "Metal stapler",
                office,
                paperco,
                "11.00",
                "3.90",
                14,
                4,
                8,
                30,
                "MAIN");

        add(
                "BOX-MED",
                "Medium Shipping Box",
                "12x9x6 carton",
                warehouse,
                packright,
                "1.35",
                "0.42",
                260,
                80,
                200,
                800,
                "WEST");
        add(
                "TAPE-PACK",
                "Packing Tape",
                "48mm x 66m",
                warehouse,
                packright,
                "3.10",
                "0.95",
                6,
                15,
                30,
                120,
                "WEST");
        add(
                "LABEL-4X6",
                "Thermal Labels 4x6",
                "Roll of 250",
                warehouse,
                packright,
                "8.75",
                "3.20",
                33,
                10,
                20,
                90,
                "WEST");
        add(
                "BUBBLE-12",
                "Bubble Wrap 12in",
                "50 ft roll",
                warehouse,
                packright,
                "16.40",
                "6.10",
                11,
                6,
                12,
                40,
                "WEST");

        add(
                "GLOVE-NIT",
                "Nitrile Gloves",
                "Box of 100",
                safety,
                guardline,
                "9.50",
                "3.80",
                4,
                8,
                16,
                50,
                "MAIN");
        add(
                "VEST-HI",
                "Hi-Vis Vest",
                "Class 2 vest",
                safety,
                guardline,
                "14.25",
                "5.60",
                19,
                6,
                10,
                40,
                "MAIN");
        add(
                "GLASS-SAFE",
                "Safety Glasses",
                "Anti-fog glasses",
                safety,
                guardline,
                "6.80",
                "2.05",
                27,
                10,
                20,
                70,
                "MAIN");

        inventory.issue("USB-C-2M", 6, "MAIN", "Demo sale", "SO-1001", "demo");
        inventory.issue("PAPER-A4", 20, "MAIN", "Office restock", "SO-1002", "demo");
        inventory.issue("HDMI-2.1", 3, "MAIN", "Demo sale", "SO-1003", "demo");
        inventory.receive("TAPE-PACK", 10, "WEST", "Emergency top-up", "PO-204", "demo");
        inventory.transfer("MOUSE-WL", 4, "EAST", "MAIN", "Rebalance", "demo");
        inventory.issue("GLOVE-NIT", 2, "MAIN", "Floor use", "SO-1004", "demo");
        inventory.adjust("NOTE-A5", 7, "MAIN", "Cycle count", "demo");

        // Age one SKU so dead-stock detection has a candidate when the clock is advanced in tests.
        store.products()
                .findBySku("STAPLER")
                .ifPresent(
                        product -> {
                            product.setCreatedAt(clock.instant().minus(Duration.ofDays(120)));
                            store.products().save(product);
                        });
        return store.products().findAll().size();
    }

    private void add(
            String sku,
            String name,
            String description,
            Category category,
            Supplier supplier,
            String price,
            String cost,
            int qty,
            int reorderPoint,
            int reorderQty,
            int maxStock,
            String location) {
        Product product = new Product();
        product.setSku(sku);
        product.setName(name);
        product.setDescription(description);
        product.setCategoryId(category.getId());
        product.setSupplierId(supplier.getId());
        product.setUnitPrice(Money.of(price));
        product.setCostPrice(Money.of(cost));
        product.setQuantityOnHand(qty);
        product.setReorderPoint(reorderPoint);
        product.setReorderQuantity(reorderQty);
        product.setMaxStock(maxStock);
        product.setUnitOfMeasure("ea");
        product.setLocation(location);
        inventory.addProduct(product);
    }
}
