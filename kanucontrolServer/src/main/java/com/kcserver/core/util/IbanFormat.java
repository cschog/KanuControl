package com.kcserver.core.util;

import java.util.Locale;

/** Einheitliche Schreibweise für Speicherung, API, Dokumente und Exporte. */
public final class IbanFormat {
    private IbanFormat() {}

    public static String format(String value) {
        if (value == null) return null;
        String compact = value.replaceAll("[\\s\\p{Z}]+", "").toUpperCase(Locale.ROOT);
        return compact.replaceAll("(.{4})(?=.)", "$1 ");
    }
}
