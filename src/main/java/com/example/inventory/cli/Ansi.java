package com.example.inventory.cli;

import com.example.inventory.model.StockStatus;

/** ANSI color helpers that honor {@code --no-color} and {@code NO_COLOR}. */
public final class Ansi {

    private final boolean enabled;

    public Ansi(boolean enabled) {
        this.enabled = enabled;
    }

    public String green(String text) {
        return wrap("32", text);
    }

    public String yellow(String text) {
        return wrap("33", text);
    }

    public String red(String text) {
        return wrap("31", text);
    }

    public String cyan(String text) {
        return wrap("36", text);
    }

    public String bold(String text) {
        return wrap("1", text);
    }

    public String dim(String text) {
        return wrap("2", text);
    }

    public String status(StockStatus status, String text) {
        return switch (status) {
            case HEALTHY -> green(text);
            case LOW -> yellow(text);
            case OUT -> red(text);
        };
    }

    private String wrap(String code, String text) {
        if (!enabled) {
            return text;
        }
        return "\u001B[" + code + "m" + text + "\u001B[0m";
    }
}
