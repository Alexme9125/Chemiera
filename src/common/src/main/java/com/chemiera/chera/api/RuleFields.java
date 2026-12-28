package com.chemiera.chera.api;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Strict, bounded access to the flat fields shared by data files, Java providers and clients. */
public final class RuleFields {
    private static final Pattern RESOURCE = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private final Map<String, String> remaining;

    RuleFields(Map<String, String> fields) {
        remaining = new HashMap<>(fields);
    }

    static String resource(String value) {
        if (value.length() > 160
                || !RESOURCE.matcher(value).matches()
                || value.contains("..")
                || value.contains(":/")
                || value.contains("//")
                || value.endsWith("/"))
            throw new IllegalArgumentException("Invalid resource ID " + value);
        return value;
    }

    /** String value, or the specified fallback when absent. */
    public String text(String key, String fallback) {
        var value = remaining.remove(key);
        return value == null ? fallback : value;
    }

    /** Optional item or fluid name, without a registry lookup on the client. */
    public String material(String key, String fallback) {
        String value = text(key, fallback);
        if (value == null) throw new IllegalArgumentException("Missing " + key);
        if (value.isEmpty() && fallback != null) return "";
        if (value.equals("minecraft:air") || value.equals("minecraft:empty"))
            throw new IllegalArgumentException("Empty material for " + key);
        return resource(value);
    }

    /** Bounded whole number, rejecting fractional and overflowing values. */
    public int integer(String key, int fallback, int min, int max) {
        String value = remaining.remove(key);
        try {
            int n = value == null ? fallback : Integer.parseInt(value);
            if (n >= min && n <= max) return n;
        } catch (NumberFormatException ignored) {
            /* Report the field and range below. */
        }
        throw new IllegalArgumentException(
                key + " must be an integer between " + min + " and " + max);
    }

    /** Finite number in the inclusive interval. */
    public double decimal(String key, double fallback, double min, double max) {
        String value = remaining.remove(key);
        try {
            double n = value == null ? fallback : Double.parseDouble(value);
            if (Double.isFinite(n) && n >= min && n <= max) return n;
        } catch (NumberFormatException ignored) {
            /* Report the field and range below. */
        }
        throw new IllegalArgumentException(key + " must be between " + min + " and " + max);
    }

    /** Boolean values are never inferred from arbitrary text or numbers. */
    public boolean bool(String key, boolean fallback) {
        return switch (text(key, Boolean.toString(fallback))) {
            case "true" -> true;
            case "false" -> false;
            default -> throw new IllegalArgumentException("Invalid boolean " + key);
        };
    }

    void finish() {
        if (!remaining.isEmpty())
            throw new IllegalArgumentException("Unknown gameplay fields " + remaining.keySet());
    }
}
