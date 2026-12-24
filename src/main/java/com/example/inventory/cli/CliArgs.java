package com.example.inventory.cli;

import com.example.inventory.model.ValidationException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Lightweight argv parser supporting {@code --flag value} and {@code --flag=value}. */
public final class CliArgs {

    private final List<String> positionals = new ArrayList<>();
    private final Map<String, String> options = new LinkedHashMap<>();
    private final Map<String, Boolean> flags = new LinkedHashMap<>();

    public static CliArgs parse(String[] args) {
        CliArgs parsed = new CliArgs();
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (arg.startsWith("--")) {
                String body = arg.substring(2);
                String key;
                String value = null;
                int eq = body.indexOf('=');
                if (eq >= 0) {
                    key = body.substring(0, eq);
                    value = body.substring(eq + 1);
                } else {
                    key = body;
                    if (i + 1 < args.length && !args[i + 1].startsWith("-")) {
                        value = args[++i];
                    }
                }
                key = key.toLowerCase(Locale.ROOT);
                if (value == null) {
                    parsed.flags.put(key, true);
                } else {
                    parsed.options.put(key, value);
                }
            } else if (arg.startsWith("-") && arg.length() == 2) {
                parsed.flags.put(arg.substring(1).toLowerCase(Locale.ROOT), true);
            } else {
                parsed.positionals.add(arg);
            }
        }
        return parsed;
    }

    public List<String> positionals() {
        return positionals;
    }

    public String positional(int index) {
        return index < positionals.size() ? positionals.get(index) : null;
    }

    public boolean flag(String name) {
        return flags.getOrDefault(name.toLowerCase(Locale.ROOT), false)
                || "true".equalsIgnoreCase(options.get(name.toLowerCase(Locale.ROOT)));
    }

    public String option(String name) {
        return options.get(name.toLowerCase(Locale.ROOT));
    }

    public String option(String name, String fallback) {
        String value = option(name);
        return value == null ? fallback : value;
    }

    public String requireOption(String name) {
        String value = option(name);
        if (value == null || value.isBlank()) {
            throw new ValidationException("Missing required option --" + name);
        }
        return value;
    }

    public int intOption(String name, int fallback) {
        String value = option(name);
        if (value == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            throw new ValidationException("Invalid integer for --" + name + ": " + value);
        }
    }

    public int requireInt(String name) {
        return intOption(name, Integer.MIN_VALUE) == Integer.MIN_VALUE && option(name) == null
                ? missingInt(name)
                : intOption(name, 0);
    }

    private int missingInt(String name) {
        throw new ValidationException("Missing required option --" + name);
    }
}
