package com.example.inventory.util;

import com.example.inventory.model.ValidationException;
import java.util.regex.Pattern;

/** Shared field validation for catalog entities. */
public final class Validators {

    private static final Pattern SKU = Pattern.compile("^[A-Z0-9][A-Z0-9._-]{1,31}$");
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern LOCATION = Pattern.compile("^[A-Z0-9][A-Z0-9_-]{0,15}$");

    private Validators() {}

    public static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(field + " is required");
        }
        return value.trim();
    }

    public static String optionalText(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static String normalizeSku(String sku) {
        String value = requireText(sku, "SKU").toUpperCase();
        if (!SKU.matcher(value).matches()) {
            throw new ValidationException(
                    "SKU must be 2-32 characters of letters, digits, '.', '_' or '-'");
        }
        return value;
    }

    public static String normalizeLocation(String location) {
        String value =
                location == null || location.isBlank() ? "MAIN" : location.trim().toUpperCase();
        if (!LOCATION.matcher(value).matches()) {
            throw new ValidationException(
                    "Location must be 1-16 characters of letters, digits, '_' or '-'");
        }
        return value;
    }

    public static void requireNonNegative(int value, String field) {
        if (value < 0) {
            throw new ValidationException(field + " must be zero or greater");
        }
    }

    public static void requirePositive(int value, String field) {
        if (value <= 0) {
            throw new ValidationException(field + " must be greater than zero");
        }
    }

    public static void requireEmail(String email) {
        if (email == null || email.isBlank()) {
            return;
        }
        if (!EMAIL.matcher(email.trim()).matches()) {
            throw new ValidationException("Invalid email address: " + email);
        }
    }
}
