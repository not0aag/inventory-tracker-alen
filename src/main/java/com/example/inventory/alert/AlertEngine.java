package com.example.inventory.alert;

import com.example.inventory.model.Alert;
import com.example.inventory.model.AlertSeverity;
import com.example.inventory.model.AlertType;
import com.example.inventory.model.NotFoundException;
import com.example.inventory.model.Product;
import com.example.inventory.model.ReorderSuggestion;
import com.example.inventory.model.StockMovement;
import com.example.inventory.model.Supplier;
import com.example.inventory.repository.InventoryStore;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Evaluates stock rules, records alerts, and produces reorder suggestions. */
public final class AlertEngine {

    private final InventoryStore store;
    private final Clock clock;
    private final int deadStockDays;
    private final List<AlertChannel> channels;

    public AlertEngine(
            InventoryStore store, Clock clock, int deadStockDays, List<AlertChannel> channels) {
        this.store = store;
        this.clock = clock;
        this.deadStockDays = deadStockDays;
        this.channels = List.copyOf(channels);
    }

    public List<Alert> evaluateAll() {
        List<Alert> raised = new ArrayList<>();
        for (Product product : store.products().findAll()) {
            raised.addAll(evaluate(product));
        }
        return raised;
    }

    public List<Alert> evaluate(Product product) {
        List<Alert> raised = new ArrayList<>();
        if (!product.isActive()) {
            closeOpen(product, AlertType.LOW_STOCK);
            closeOpen(product, AlertType.OUT_OF_STOCK);
            closeOpen(product, AlertType.OVERSTOCK);
            closeOpen(product, AlertType.DEAD_STOCK);
            return raised;
        }
        if (product.isOutOfStock()) {
            closeOpen(product, AlertType.LOW_STOCK);
            raised.add(
                    raise(
                            product,
                            AlertType.OUT_OF_STOCK,
                            AlertSeverity.CRITICAL,
                            "Out of stock. Suggested reorder: " + suggestedQuantity(product)));
        } else if (product.isLowStock()) {
            closeOpen(product, AlertType.OUT_OF_STOCK);
            raised.add(
                    raise(
                            product,
                            AlertType.LOW_STOCK,
                            AlertSeverity.WARNING,
                            "Low stock: "
                                    + product.getQuantityOnHand()
                                    + " on hand, reorder point "
                                    + product.getReorderPoint()
                                    + ". Suggested reorder: "
                                    + suggestedQuantity(product)));
        } else {
            closeOpen(product, AlertType.LOW_STOCK);
            closeOpen(product, AlertType.OUT_OF_STOCK);
        }
        if (product.isOverstock()) {
            raised.add(
                    raise(
                            product,
                            AlertType.OVERSTOCK,
                            AlertSeverity.INFO,
                            "Overstock: "
                                    + product.getQuantityOnHand()
                                    + " exceeds max "
                                    + product.getMaxStock()));
        } else {
            closeOpen(product, AlertType.OVERSTOCK);
        }
        if (isDeadStock(product)) {
            raised.add(
                    raise(
                            product,
                            AlertType.DEAD_STOCK,
                            AlertSeverity.INFO,
                            "No stock movement in " + deadStockDays + " days"));
        } else {
            closeOpen(product, AlertType.DEAD_STOCK);
        }
        return raised.stream().filter(a -> a != null).toList();
    }

    /**
     * Original {@code InventoryTracker.alertLowStock} equivalent: returns a message when quantity
     * is strictly below the threshold.
     */
    public String alertLowStock(Product product, int threshold) {
        if (product.isBelowThreshold(threshold)) {
            return "Alert: Stock level is low! Current: " + product.getQuantityOnHand();
        }
        return null;
    }

    public List<Alert> listActive() {
        Instant now = clock.instant();
        return store.alerts().findAll().stream().filter(a -> a.isActive(now)).toList();
    }

    public List<Alert> history() {
        return store.alerts().findAll();
    }

    public Alert acknowledge(long id) {
        Alert alert =
                store.alerts()
                        .findById(id)
                        .orElseThrow(() -> new NotFoundException("Alert not found: " + id));
        alert.setAcknowledged(true);
        alert.setAcknowledgedAt(clock.instant());
        return store.alerts().save(alert);
    }

    public Alert snooze(long id, Duration duration) {
        Alert alert =
                store.alerts()
                        .findById(id)
                        .orElseThrow(() -> new NotFoundException("Alert not found: " + id));
        alert.setSnoozedUntil(clock.instant().plus(duration));
        return store.alerts().save(alert);
    }

    public List<ReorderSuggestion> reorderSuggestions() {
        List<ReorderSuggestion> suggestions = new ArrayList<>();
        for (Product product : store.products().findAll()) {
            if (!product.isActive()) {
                continue;
            }
            if (product.isOutOfStock() || product.isLowStock()) {
                int lead = 0;
                if (product.getSupplierId() != null) {
                    lead =
                            store.suppliers()
                                    .findById(product.getSupplierId())
                                    .map(Supplier::getLeadTimeDays)
                                    .orElse(0);
                }
                int suggested = suggestedQuantity(product);
                suggestions.add(
                        new ReorderSuggestion(
                                product.getId(),
                                product.getSku(),
                                product.getName(),
                                product.getQuantityOnHand(),
                                product.getReorderPoint(),
                                suggested,
                                lead,
                                product.isOutOfStock()
                                        ? "Out of stock"
                                        : "At or below reorder point"));
            }
        }
        return suggestions;
    }

    public int suggestedQuantity(Product product) {
        int base = Math.max(product.getReorderQuantity(), 1);
        int deficit = Math.max(0, product.getReorderPoint() - product.getQuantityOnHand());
        return Math.max(base, deficit + product.getReorderQuantity());
    }

    private boolean isDeadStock(Product product) {
        if (product.getQuantityOnHand() <= 0) {
            return false;
        }
        List<StockMovement> movements = store.movements().findByProductId(product.getId());
        Instant cutoff = clock.instant().minus(Duration.ofDays(deadStockDays));
        if (movements.isEmpty()) {
            return product.getCreatedAt() != null && product.getCreatedAt().isBefore(cutoff);
        }
        Instant last = movements.get(movements.size() - 1).getTimestamp();
        return last != null && last.isBefore(cutoff);
    }

    private Alert raise(Product product, AlertType type, AlertSeverity severity, String message) {
        List<Alert> open = store.alerts().findOpenByProductAndType(product.getId(), type);
        Instant now = clock.instant();
        if (!open.isEmpty()) {
            Alert existing = open.get(0);
            existing.setSeverity(severity);
            existing.setMessage(message);
            existing.setSuggestedReorderQuantity(suggestedQuantity(product));
            if (existing.isActive(now)
                    || (existing.getSnoozedUntil() != null
                            && existing.getSnoozedUntil().isAfter(now))) {
                store.alerts().save(existing);
                return null;
            }
        }
        Alert alert = new Alert();
        alert.setType(type);
        alert.setSeverity(severity);
        alert.setProductId(product.getId());
        alert.setSku(product.getSku());
        alert.setMessage(message);
        alert.setSuggestedReorderQuantity(suggestedQuantity(product));
        alert.setCreatedAt(now);
        Alert saved = store.alerts().save(alert);
        for (AlertChannel channel : channels) {
            channel.publish(saved);
        }
        return saved;
    }

    private void closeOpen(Product product, AlertType type) {
        Instant now = clock.instant();
        for (Alert alert : store.alerts().findOpenByProductAndType(product.getId(), type)) {
            alert.setAcknowledged(true);
            alert.setAcknowledgedAt(now);
            store.alerts().save(alert);
        }
    }
}
