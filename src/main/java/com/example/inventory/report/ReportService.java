package com.example.inventory.report;

import com.example.inventory.model.MovementType;
import com.example.inventory.model.Product;
import com.example.inventory.model.StockMovement;
import com.example.inventory.model.Supplier;
import com.example.inventory.repository.InventoryStore;
import com.example.inventory.util.Money;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Valuation, turnover, ABC, movement history, and days-of-stock forecasts. */
public final class ReportService {

    private final InventoryStore store;
    private final Clock clock;

    public ReportService(InventoryStore store, Clock clock) {
        this.store = store;
        this.clock = clock;
    }

    public ValuationReport valuation() {
        List<ValuationReport.ValuationLine> lines = new ArrayList<>();
        int units = 0;
        BigDecimal cost = Money.zero();
        BigDecimal retail = Money.zero();
        for (Product product : activeProducts()) {
            BigDecimal costValue =
                    Money.multiply(product.getCostPrice(), product.getQuantityOnHand());
            BigDecimal retailValue =
                    Money.multiply(product.getUnitPrice(), product.getQuantityOnHand());
            BigDecimal margin = Money.normalize(retailValue.subtract(costValue));
            lines.add(
                    new ValuationReport.ValuationLine(
                            product.getSku(),
                            product.getName(),
                            product.getQuantityOnHand(),
                            product.getCostPrice(),
                            product.getUnitPrice(),
                            costValue,
                            retailValue,
                            margin));
            units += product.getQuantityOnHand();
            cost = cost.add(costValue);
            retail = retail.add(retailValue);
        }
        return new ValuationReport(
                lines.size(),
                units,
                Money.normalize(cost),
                Money.normalize(retail),
                Money.normalize(retail.subtract(cost)),
                lines);
    }

    public TurnoverReport turnover(Instant from, Instant to) {
        Instant start = from == null ? clock.instant().minus(Duration.ofDays(365)) : from;
        Instant end = to == null ? clock.instant() : to;
        List<TurnoverReport.MoverLine> movers = new ArrayList<>();
        BigDecimal cogs = Money.zero();
        for (Product product : activeProducts()) {
            int issued = 0;
            for (StockMovement movement :
                    store.movements().findByProductAndRange(product.getId(), start, end)) {
                if (movement.getType() == MovementType.ISSUE) {
                    issued += Math.abs(movement.getQuantity());
                }
            }
            BigDecimal value = Money.multiply(product.getCostPrice(), issued);
            cogs = cogs.add(value);
            movers.add(
                    new TurnoverReport.MoverLine(
                            product.getSku(), product.getName(), issued, value));
        }
        movers.sort(Comparator.comparing(TurnoverReport.MoverLine::issuedQuantity).reversed());
        BigDecimal inventory = valuation().inventoryCost();
        BigDecimal ratio =
                inventory.compareTo(BigDecimal.ZERO) == 0
                        ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                        : cogs.divide(inventory, 2, RoundingMode.HALF_UP);
        int split = Math.max(1, movers.size() / 3);
        List<TurnoverReport.MoverLine> fast = movers.subList(0, Math.min(split, movers.size()));
        List<TurnoverReport.MoverLine> slow =
                movers.subList(Math.max(0, movers.size() - split), movers.size());
        return new TurnoverReport(
                Money.normalize(cogs), inventory, ratio, List.copyOf(fast), List.copyOf(slow));
    }

    public AbcReport abc() {
        List<AbcReport.AbcLine> raw = new ArrayList<>();
        BigDecimal total = Money.zero();
        for (Product product : activeProducts()) {
            int issued = 0;
            for (StockMovement movement : store.movements().findByProductId(product.getId())) {
                if (movement.getType() == MovementType.ISSUE) {
                    issued += Math.abs(movement.getQuantity());
                }
            }
            BigDecimal value =
                    issued > 0
                            ? Money.multiply(product.getCostPrice(), issued)
                            : Money.multiply(product.getCostPrice(), product.getQuantityOnHand());
            total = total.add(value);
            raw.add(
                    new AbcReport.AbcLine(
                            product.getSku(), product.getName(), value, null, null, null));
        }
        raw.sort(Comparator.comparing(AbcReport.AbcLine::annualValue).reversed());
        List<AbcReport.AbcLine> lines = new ArrayList<>();
        BigDecimal cumulative = BigDecimal.ZERO;
        for (AbcReport.AbcLine line : raw) {
            BigDecimal share =
                    total.compareTo(BigDecimal.ZERO) == 0
                            ? BigDecimal.ZERO
                            : line.annualValue()
                                    .multiply(BigDecimal.valueOf(100))
                                    .divide(total, 2, RoundingMode.HALF_UP);
            cumulative = cumulative.add(share);
            String classification;
            if (cumulative.compareTo(BigDecimal.valueOf(80)) <= 0 || lines.isEmpty()) {
                classification = "A";
            } else if (cumulative.compareTo(BigDecimal.valueOf(95)) <= 0) {
                classification = "B";
            } else {
                classification = "C";
            }
            lines.add(
                    new AbcReport.AbcLine(
                            line.sku(),
                            line.name(),
                            line.annualValue(),
                            share,
                            cumulative
                                    .min(BigDecimal.valueOf(100))
                                    .setScale(2, RoundingMode.HALF_UP),
                            classification));
        }
        return new AbcReport(lines);
    }

    public List<StockMovement> movements(String sku, Instant from, Instant to) {
        if (sku == null || sku.isBlank()) {
            return store.movements().findAll().stream()
                    .filter(m -> from == null || !m.getTimestamp().isBefore(from))
                    .filter(m -> to == null || !m.getTimestamp().isAfter(to))
                    .toList();
        }
        Product product =
                store.products()
                        .findBySku(sku.toUpperCase())
                        .orElseThrow(
                                () ->
                                        new com.example.inventory.model.NotFoundException(
                                                "Product not found: " + sku));
        return store.movements().findByProductAndRange(product.getId(), from, to);
    }

    public ForecastReport forecast(int lookbackDays) {
        int days = Math.max(1, lookbackDays);
        Instant from = clock.instant().minus(Duration.ofDays(days));
        Instant to = clock.instant();
        List<ForecastReport.ForecastLine> lines = new ArrayList<>();
        for (Product product : activeProducts()) {
            int issued = 0;
            for (StockMovement movement :
                    store.movements().findByProductAndRange(product.getId(), from, to)) {
                if (movement.getType() == MovementType.ISSUE) {
                    issued += Math.abs(movement.getQuantity());
                }
            }
            BigDecimal daily =
                    BigDecimal.valueOf(issued)
                            .divide(BigDecimal.valueOf(days), 4, RoundingMode.HALF_UP);
            BigDecimal remaining =
                    daily.compareTo(BigDecimal.ZERO) == 0
                            ? null
                            : BigDecimal.valueOf(product.getQuantityOnHand())
                                    .divide(daily, 1, RoundingMode.HALF_UP);
            int lead = 0;
            if (product.getSupplierId() != null) {
                lead =
                        store.suppliers()
                                .findById(product.getSupplierId())
                                .map(Supplier::getLeadTimeDays)
                                .orElse(0);
            }
            int suggestedRop =
                    daily.multiply(BigDecimal.valueOf(Math.max(lead, 1)))
                            .setScale(0, RoundingMode.CEILING)
                            .intValue();
            int suggestedQty = Math.max(product.getReorderQuantity(), suggestedRop);
            lines.add(
                    new ForecastReport.ForecastLine(
                            product.getSku(),
                            product.getName(),
                            product.getQuantityOnHand(),
                            daily,
                            remaining,
                            lead,
                            suggestedRop,
                            suggestedQty));
        }
        return new ForecastReport(lines);
    }

    private List<Product> activeProducts() {
        return store.products().findAll().stream().filter(Product::isActive).toList();
    }
}
