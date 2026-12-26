package com.doubleclick.marktinhome.importer;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Reads one Firebase Realtime Database export and imports it step by step. Safe to run twice on the same file. */
@Component
public class FirebaseImporter {

    /**
     * Legacy key → new id, shared by the steps during one run. Each map starts with every row that already has a
     * {@code legacy_id}, so re-runs and partial files resolve; a step adds a key only after its record is written.
     */
    public static final class Lookups {
        public final Map<String, Long> users;
        public final Map<String, Long> children;
        public final Map<String, Long> products;
        public final Map<String, Long> groups;
        public final Map<String, Long> posts;
        public final Map<String, Long> postComments;

        Lookups(JdbcTemplate jdbc) {
            users = load(jdbc, "users");
            children = load(jdbc, "child_categories");
            products = load(jdbc, "products");
            groups = load(jdbc, "community_groups");
            posts = load(jdbc, "posts");
            postComments = load(jdbc, "post_comments");
        }

        /** Every {@code legacy_id → id} of a table (a fixed table name, never user input). */
        public static Map<String, Long> load(JdbcTemplate jdbc, String table) {
            Map<String, Long> ids = new HashMap<>();
            jdbc.query("SELECT id, legacy_id FROM " + table + " WHERE legacy_id IS NOT NULL",
                    rs -> {
                        ids.put(rs.getString(2), rs.getLong(1));
                    });
            return ids;
        }
    }

    private final JdbcTemplate jdbc;
    private final CatalogImport catalog;
    private final SocialImport social;

    public FirebaseImporter(JdbcTemplate jdbc, CatalogImport catalog, SocialImport social) {
        this.jdbc = jdbc;
        this.catalog = catalog;
        this.social = social;
    }

    /**
     * Imports the export at {@code file}. A bad record is a skip in the report; the file as a whole failing to
     * read or parse as a JSON object is an {@link IOException}.
     */
    public ImportReport run(Path file) throws IOException {
        ImportReport report = new ImportReport();
        run(file, report);
        return report;
    }

    /**
     * Imports into {@code report}, so a caller still has what was imported and skipped when a failure outside
     * any record (the database going away, say) stops the run with a {@link RuntimeException}.
     */
    public void run(Path file, ImportReport report) throws IOException {
        JsonNode root;
        try {
            root = JsonMapper.shared().readTree(Files.readAllBytes(file));
        } catch (JacksonException e) {
            throw new IOException("The import file is not valid JSON: " + e.getOriginalMessage(), e);
        }
        if (root == null || !root.isObject()) {
            throw new IOException("The import file is not a JSON object.");
        }
        Lookups ids = new Lookups(jdbc);
        catalog.run(root, report, ids);
        social.run(root, report, ids);
    }
}
