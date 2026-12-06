package com.rd150.webapp.dto;

import java.util.Locale;

public final class InputNormalization {

    private InputNormalization() {
    }

    public static String normalizeName(String value) {
        if (value == null) return null;
        return value.trim().replaceAll("\\s+", " ");
    }

    public static String normalizeEmail(String value) {
        if (value == null) return null;
        return value.trim().toLowerCase(Locale.ROOT);
    }

    public static String normalizeUsername(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        while (trimmed.startsWith("@")) {
            trimmed = trimmed.substring(1).trim();
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }
}
