package com.example.inventory.report;

import java.math.BigDecimal;
import java.util.List;

public record ForecastReport(List<ForecastLine> lines) {

    public record ForecastLine(
            String sku,
            String name,
            int quantityOnHand,
            BigDecimal averageDailyUsage,
            BigDecimal daysOfStockRemaining,
            int leadTimeDays,
            int suggestedReorderPoint,
            int suggestedReorderQuantity) {}
}
