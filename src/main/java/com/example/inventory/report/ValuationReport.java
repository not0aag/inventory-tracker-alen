package com.example.inventory.report;

import java.math.BigDecimal;
import java.util.List;

public record ValuationReport(
        int productCount,
        int totalUnits,
        BigDecimal inventoryCost,
        BigDecimal retailValue,
        BigDecimal potentialMargin,
        List<ValuationLine> lines) {

    public record ValuationLine(
            String sku,
            String name,
            int quantity,
            BigDecimal costPrice,
            BigDecimal unitPrice,
            BigDecimal costValue,
            BigDecimal retailValue,
            BigDecimal margin) {}
}
