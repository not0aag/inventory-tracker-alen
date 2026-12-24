package com.example.inventory.repository.json;

import com.example.inventory.model.Alert;
import com.example.inventory.model.Category;
import com.example.inventory.model.Product;
import com.example.inventory.model.StockMovement;
import com.example.inventory.model.Supplier;
import java.util.ArrayList;
import java.util.List;

/** On-disk JSON document for the file-backed store. */
public class JsonSnapshot {

    private int schemaVersion = 1;
    private long nextProductId = 1;
    private long nextCategoryId = 1;
    private long nextSupplierId = 1;
    private long nextMovementId = 1;
    private long nextAlertId = 1;
    private List<Product> products = new ArrayList<>();
    private List<Category> categories = new ArrayList<>();
    private List<Supplier> suppliers = new ArrayList<>();
    private List<StockMovement> movements = new ArrayList<>();
    private List<Alert> alerts = new ArrayList<>();

    public int getSchemaVersion() {
        return schemaVersion;
    }

    public void setSchemaVersion(int schemaVersion) {
        this.schemaVersion = schemaVersion;
    }

    public long getNextProductId() {
        return nextProductId;
    }

    public void setNextProductId(long nextProductId) {
        this.nextProductId = nextProductId;
    }

    public long getNextCategoryId() {
        return nextCategoryId;
    }

    public void setNextCategoryId(long nextCategoryId) {
        this.nextCategoryId = nextCategoryId;
    }

    public long getNextSupplierId() {
        return nextSupplierId;
    }

    public void setNextSupplierId(long nextSupplierId) {
        this.nextSupplierId = nextSupplierId;
    }

    public long getNextMovementId() {
        return nextMovementId;
    }

    public void setNextMovementId(long nextMovementId) {
        this.nextMovementId = nextMovementId;
    }

    public long getNextAlertId() {
        return nextAlertId;
    }

    public void setNextAlertId(long nextAlertId) {
        this.nextAlertId = nextAlertId;
    }

    public List<Product> getProducts() {
        return products;
    }

    public void setProducts(List<Product> products) {
        this.products = products == null ? new ArrayList<>() : products;
    }

    public List<Category> getCategories() {
        return categories;
    }

    public void setCategories(List<Category> categories) {
        this.categories = categories == null ? new ArrayList<>() : categories;
    }

    public List<Supplier> getSuppliers() {
        return suppliers;
    }

    public void setSuppliers(List<Supplier> suppliers) {
        this.suppliers = suppliers == null ? new ArrayList<>() : suppliers;
    }

    public List<StockMovement> getMovements() {
        return movements;
    }

    public void setMovements(List<StockMovement> movements) {
        this.movements = movements == null ? new ArrayList<>() : movements;
    }

    public List<Alert> getAlerts() {
        return alerts;
    }

    public void setAlerts(List<Alert> alerts) {
        this.alerts = alerts == null ? new ArrayList<>() : alerts;
    }
}
