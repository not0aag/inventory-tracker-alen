package com.example.inventory.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.inventory.model.ValidationException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class MoneyAndValidatorsTest {

    @Test
    void moneyRoundsHalfUpToTwoPlaces() {
        assertThat(Money.of("1.235")).isEqualByComparingTo("1.24");
        assertThat(Money.multiply(new BigDecimal("2.50"), 3)).isEqualByComparingTo("7.50");
        assertThatThrownBy(() -> Money.requireNonNegative(new BigDecimal("-0.01"), "price"))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void skuAndLocationAreNormalized() {
        assertThat(Validators.normalizeSku("usb-c-2m")).isEqualTo("USB-C-2M");
        assertThat(Validators.normalizeLocation("east")).isEqualTo("EAST");
        assertThatThrownBy(() -> Validators.normalizeSku("!"))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> Validators.requireEmail("not-an-email"))
                .isInstanceOf(ValidationException.class);
    }
}
