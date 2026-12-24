package com.example.inventory.report;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.inventory.AppContext;
import com.example.inventory.model.Product;
import com.example.inventory.util.Money;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ReportServiceTest {

    private AppContext app;

    @BeforeEach
    void setUp() {
        app = AppContext.inMemory();
        Product product = new Product();
        product.setSku("REP-1");
        product.setName("Report item");
        product.setUnitPrice(Money.of("10.00"));
        product.setCostPrice(Money.of("4.00"));
        product.setQuantityOnHand(5);
        product.setReorderPoint(2);
        product.setReorderQuantity(4);
        app.inventory().addProduct(product);
        app.inventory().issue("REP-1", 2, "MAIN", "Sale", "SO-9", "tester");
    }

    @AfterEach
    void tearDown() {
        app.close();
    }

    @Test
    void valuationTurnoverAbcAndForecastAreComputed() {
        ValuationReport valuation = app.reports().valuation();
        assertThat(valuation.totalUnits()).isEqualTo(3);
        assertThat(valuation.inventoryCost()).isEqualByComparingTo("12.00");
        assertThat(valuation.retailValue()).isEqualByComparingTo("30.00");
        assertThat(valuation.potentialMargin()).isEqualByComparingTo("18.00");

        TurnoverReport turnover = app.reports().turnover(null, null);
        assertThat(turnover.costOfGoodsIssued()).isEqualByComparingTo("8.00");

        AbcReport abc = app.reports().abc();
        assertThat(abc.lines()).isNotEmpty();
        assertThat(abc.lines().get(0).classification()).isEqualTo("A");

        ForecastReport forecast = app.reports().forecast(30);
        assertThat(forecast.lines()).hasSize(1);
        assertThat(forecast.lines().get(0).averageDailyUsage())
                .isGreaterThan(java.math.BigDecimal.ZERO);
        assertThat(app.reports().movements("REP-1", null, null)).isNotEmpty();
    }
}
