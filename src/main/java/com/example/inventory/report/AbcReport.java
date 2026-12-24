package com.example.inventory.report;

import java.math.BigDecimal;
import java.util.List;

public record AbcReport(List<AbcLine> lines) {

    public record AbcLine(
            String sku,
            String name,
            BigDecimal annualValue,
            BigDecimal sharePercent,
            BigDecimal cumulativePercent,
            String classification) {}
}
