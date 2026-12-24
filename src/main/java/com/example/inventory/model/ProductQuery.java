package com.example.inventory.model;

/** Filter, sort, and pagination options for product listing. */
public final class ProductQuery {

    public enum SortField {
        SKU,
        NAME,
        QUANTITY,
        PRICE,
        UPDATED
    }

    private String search;
    private Long categoryId;
    private Long supplierId;
    private Boolean active;
    private StockStatus status;
    private String location;
    private SortField sortField = SortField.SKU;
    private boolean ascending = true;
    private int offset;
    private int limit = Integer.MAX_VALUE;

    public String getSearch() {
        return search;
    }

    public ProductQuery setSearch(String search) {
        this.search = search;
        return this;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public ProductQuery setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
        return this;
    }

    public Long getSupplierId() {
        return supplierId;
    }

    public ProductQuery setSupplierId(Long supplierId) {
        this.supplierId = supplierId;
        return this;
    }

    public Boolean getActive() {
        return active;
    }

    public ProductQuery setActive(Boolean active) {
        this.active = active;
        return this;
    }

    public StockStatus getStatus() {
        return status;
    }

    public ProductQuery setStatus(StockStatus status) {
        this.status = status;
        return this;
    }

    public String getLocation() {
        return location;
    }

    public ProductQuery setLocation(String location) {
        this.location = location;
        return this;
    }

    public SortField getSortField() {
        return sortField;
    }

    public ProductQuery setSortField(SortField sortField) {
        this.sortField = sortField == null ? SortField.SKU : sortField;
        return this;
    }

    public boolean isAscending() {
        return ascending;
    }

    public ProductQuery setAscending(boolean ascending) {
        this.ascending = ascending;
        return this;
    }

    public int getOffset() {
        return offset;
    }

    public ProductQuery setOffset(int offset) {
        this.offset = Math.max(0, offset);
        return this;
    }

    public int getLimit() {
        return limit;
    }

    public ProductQuery setLimit(int limit) {
        this.limit = limit <= 0 ? Integer.MAX_VALUE : limit;
        return this;
    }
}
