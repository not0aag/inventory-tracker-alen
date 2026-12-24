package com.example.inventory.io;

import java.util.List;

public record ImportResult(
        int created, int updated, int skipped, boolean dryRun, List<RowError> errors) {

    public record RowError(int rowNumber, String reason) {}

    public boolean hasErrors() {
        return errors != null && !errors.isEmpty();
    }
}
