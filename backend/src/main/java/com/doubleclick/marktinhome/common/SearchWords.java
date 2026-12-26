package com.doubleclick.marktinhome.common;

import java.util.Arrays;
import java.util.List;

/**
 * Splits a search query into words and turns each into a LIKE "contains" pattern.
 * Patterns use {@code ESCAPE '!'}: a backslash escape would itself need escaping in a MariaDB/MySQL string
 * literal unless NO_BACKSLASH_ESCAPES is set, while '!' means the same in every sql_mode.
 */
public final class SearchWords {

    public static final int MAX_WORDS = 8;

    private SearchWords() {
    }

    /** The query's whitespace-separated words, at most {@link #MAX_WORDS}; empty for a blank query. */
    public static List<String> of(String query) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        return Arrays.stream(query.trim().split("\\s+")).limit(MAX_WORDS).toList();
    }

    /** {@code %word%} with '!', '%' and '_' escaped by '!', for {@code LIKE ? ESCAPE '!'}. */
    public static String contains(String word) {
        return "%" + word.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }
}
