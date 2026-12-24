package com.example.inventory.util;

import com.example.inventory.model.ValidationException;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** Currency helpers using scale-2 HALF_UP rounding. */
public final class Money {

    public static final int SCALE = 2;
    public static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    private Money() {}

    public static BigDecimal of(String value) {
        if (value == null || value.isBlank()) {
            return zero();
        }
        try {
            return normalize(new BigDecimal(value.trim()));
        } catch (NumberFormatException ex) {
            throw new ValidationException("Invalid money amount: " + value);
        }
    }

    public static BigDecimal of(BigDecimal value) {
        return value == null ? zero() : normalize(value);
    }

    public static BigDecimal zero() {
        return BigDecimal.ZERO.setScale(SCALE, ROUNDING);
    }

    public static BigDecimal normalize(BigDecimal value) {
        return value.setScale(SCALE, ROUNDING);
    }

    public static BigDecimal multiply(BigDecimal amount, int quantity) {
        return normalize(of(amount).multiply(BigDecimal.valueOf(quantity)));
    }

    public static void requireNonNegative(BigDecimal value, String field) {
        if (value == null || value.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException(field + " must be zero or greater");
        }
    }
}
