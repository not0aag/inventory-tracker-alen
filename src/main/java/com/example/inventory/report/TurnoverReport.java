package com.example.inventory.report;

import java.math.BigDecimal;
import java.util.List;

public record TurnoverReport(
        BigDecimal costOfGoodsIssued,
        BigDecimal averageInventoryCost,
        BigDecimal turnoverRatio,
        List<MoverLine> fastMovers,
        List<MoverLine> slowMovers) {

    public record MoverLine(String sku, String name, int issuedQuantity, BigDecimal issuedValue) {}
}
