package com.doubleclick.marktinhome.importer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What one import run wrote (rows per table, in insertion order) and what it skipped, with reasons. */
public final class ImportReport {

    /** One skipped record; {@code path} is like {@code product/-Nabc}. */
    public record Skip(String path, String reason) {
    }

    private final Map<String, Integer> imported = new LinkedHashMap<>();
    private final List<Skip> skipped = new ArrayList<>();

    public void count(String table, int n) {
        imported.merge(table, n, Integer::sum);
    }

    public void skip(String path, String reason) {
        skipped.add(new Skip(path, reason));
    }

    public Map<String, Integer> imported() {
        return Collections.unmodifiableMap(imported);
    }

    public List<Skip> skipped() {
        return Collections.unmodifiableList(skipped);
    }

    /** Skip counts grouped by reason, most frequent first. */
    public Map<String, Integer> skipsByReason() {
        Map<String, Integer> byReason = new LinkedHashMap<>();
        skipped.forEach(s -> byReason.merge(s.reason(), 1, Integer::sum));
        Map<String, Integer> sorted = new LinkedHashMap<>();
        byReason.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .forEach(e -> sorted.put(e.getKey(), e.getValue()));
        return sorted;
    }

    /** The counts as they are now, so a record that is rolled back can take its counts back. */
    Map<String, Integer> mark() {
        return new LinkedHashMap<>(imported);
    }

    void reset(Map<String, Integer> mark) {
        imported.clear();
        imported.putAll(mark);
    }
}
