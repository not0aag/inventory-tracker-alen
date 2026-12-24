package com.example.inventory.model;

import java.time.Instant;
import java.util.Objects;

/** Generated inventory alert that can be acknowledged or snoozed. */
public final class Alert {

    private long id;
    private AlertType type;
    private AlertSeverity severity;
    private long productId;
    private String sku;
    private String message;
    private int suggestedReorderQuantity;
    private boolean acknowledged;
    private Instant snoozedUntil;
    private Instant createdAt;
    private Instant acknowledgedAt;

    public Alert() {}

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public AlertType getType() {
        return type;
    }

    public void setType(AlertType type) {
        this.type = type;
    }

    public AlertSeverity getSeverity() {
        return severity;
    }

    public void setSeverity(AlertSeverity severity) {
        this.severity = severity;
    }

    public long getProductId() {
        return productId;
    }

    public void setProductId(long productId) {
        this.productId = productId;
    }

    public String getSku() {
        return sku;
    }

    public void setSku(String sku) {
        this.sku = sku;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public int getSuggestedReorderQuantity() {
        return suggestedReorderQuantity;
    }

    public void setSuggestedReorderQuantity(int suggestedReorderQuantity) {
        this.suggestedReorderQuantity = suggestedReorderQuantity;
    }

    public boolean isAcknowledged() {
        return acknowledged;
    }

    public void setAcknowledged(boolean acknowledged) {
        this.acknowledged = acknowledged;
    }

    public Instant getSnoozedUntil() {
        return snoozedUntil;
    }

    public void setSnoozedUntil(Instant snoozedUntil) {
        this.snoozedUntil = snoozedUntil;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getAcknowledgedAt() {
        return acknowledgedAt;
    }

    public void setAcknowledgedAt(Instant acknowledgedAt) {
        this.acknowledgedAt = acknowledgedAt;
    }

    public boolean isActive(Instant now) {
        if (acknowledged) {
            return false;
        }
        return snoozedUntil == null || !snoozedUntil.isAfter(now);
    }

    public Alert copy() {
        Alert copy = new Alert();
        copy.id = id;
        copy.type = type;
        copy.severity = severity;
        copy.productId = productId;
        copy.sku = sku;
        copy.message = message;
        copy.suggestedReorderQuantity = suggestedReorderQuantity;
        copy.acknowledged = acknowledged;
        copy.snoozedUntil = snoozedUntil;
        copy.createdAt = createdAt;
        copy.acknowledgedAt = acknowledgedAt;
        return copy;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Alert alert)) {
            return false;
        }
        return id == alert.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
