package com.doubleclick.marktinhome.importer;

import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/** Readers for the old Firebase values. Every reader turns a missing or unusable value into null (or an empty list). */
public final class LegacyValues {

    private LegacyValues() {
    }

    /**
     * Parses an {@code ArrayList.toString()} string like {@code "[a, b, c]"}: one leading {@code [} and one
     * trailing {@code ]} are removed, the rest is split on {@code ", "}, trimmed, and blank items are dropped.
     */
    public static List<String> parseList(String s) {
        List<String> out = new ArrayList<>();
        if (s == null) {
            return out;
        }
        String body = s.trim();
        if (body.startsWith("[")) {
            body = body.substring(1);
        }
        if (body.endsWith("]")) {
            body = body.substring(0, body.length() - 1);
        }
        for (String item : body.split(", ")) {
            String t = item.trim();
            if (!t.isEmpty()) {
                out.add(t);
            }
        }
        return out;
    }

    /** {@code #RRGGBB} for a signed Android ARGB int; the alpha byte is dropped. */
    public static String colorHex(long argb) {
        return String.format("#%06X", argb & 0xFFFFFF);
    }

    /** Epoch millis (a number or a numeric string, sign ignored) as a UTC time, or null. */
    public static OffsetDateTime time(JsonNode millis) {
        BigDecimal n = number(millis);
        if (n == null) {
            return null;
        }
        try {
            return Instant.ofEpochMilli(Math.abs(n.longValueExact())).atOffset(ZoneOffset.UTC);
        } catch (ArithmeticException | java.time.DateTimeException e) {
            return null;
        }
    }

    /** The field as trimmed text (numbers and booleans included), or null when missing, blank or not a value. */
    public static String text(JsonNode object, String field) {
        return object == null ? null : text(object.get(field));
    }

    /** A scalar value as trimmed text, or null when missing, blank or not a value. */
    public static String text(JsonNode value) {
        if (value == null || value.isNull() || value.isMissingNode() || !value.isValueNode()) {
            return null;
        }
        String s = value.isString() ? value.stringValue() : value.toString();
        s = s == null ? null : s.trim();
        return s == null || s.isEmpty() ? null : s;
    }

    /** The field as a number (a JSON number or a numeric string), or null. */
    public static BigDecimal number(JsonNode object, String field) {
        return object == null ? null : number(object.get(field));
    }

    /** The largest magnitude a value may have (epoch millis and prices are far below it). */
    static final BigDecimal MAX_MAGNITUDE = new BigDecimal("1E+15");

    /**
     * A JSON number or a numeric string as a number, or null. A value above 10^15 in magnitude (like
     * {@code "1e999999999"}) is not a number: scaling or converting it would be unbounded work.
     */
    public static BigDecimal number(JsonNode value) {
        if (value == null) {
            return null;
        }
        BigDecimal n;
        try {
            if (value.isNumber()) {
                n = value.decimalValue();
            } else {
                String s = text(value);
                if (s == null) {
                    return null;
                }
                n = new BigDecimal(s);
            }
        } catch (NumberFormatException | ArithmeticException e) {
            return null;
        }
        return n.abs().compareTo(MAX_MAGNITUDE) > 0 ? null : n;
    }

    /** At most {@code max} characters (cut by code points), or null for null. */
    public static String cut(String s, int max) {
        if (s == null || s.codePointCount(0, s.length()) <= max) {
            return s;
        }
        return s.substring(0, s.offsetByCodePoints(0, max));
    }
}
