package com.example.inventory.cli;

import java.util.ArrayList;
import java.util.List;

/** Renders aligned ASCII tables for CLI output. */
public final class TableFormatter {

    private TableFormatter() {}

    public static String render(List<String> headers, List<List<String>> rows) {
        int cols = headers.size();
        int[] widths = new int[cols];
        for (int i = 0; i < cols; i++) {
            widths[i] = visibleLength(headers.get(i));
        }
        for (List<String> row : rows) {
            for (int i = 0; i < cols; i++) {
                String cell = i < row.size() ? row.get(i) : "";
                widths[i] = Math.max(widths[i], visibleLength(cell));
            }
        }
        StringBuilder out = new StringBuilder();
        appendRow(out, headers, widths);
        appendSeparator(out, widths);
        for (List<String> row : rows) {
            List<String> padded = new ArrayList<>();
            for (int i = 0; i < cols; i++) {
                padded.add(i < row.size() ? row.get(i) : "");
            }
            appendRow(out, padded, widths);
        }
        return out.toString();
    }

    private static void appendRow(StringBuilder out, List<String> cells, int[] widths) {
        for (int i = 0; i < widths.length; i++) {
            if (i > 0) {
                out.append("  ");
            }
            String cell = cells.get(i);
            out.append(cell);
            int pad = widths[i] - visibleLength(cell);
            out.append(" ".repeat(Math.max(0, pad)));
        }
        out.append('\n');
    }

    private static void appendSeparator(StringBuilder out, int[] widths) {
        for (int i = 0; i < widths.length; i++) {
            if (i > 0) {
                out.append("  ");
            }
            out.append("-".repeat(widths[i]));
        }
        out.append('\n');
    }

    static int visibleLength(String text) {
        if (text == null) {
            return 0;
        }
        return text.replaceAll("\u001B\\[[0-9;]*m", "").length();
    }
}
