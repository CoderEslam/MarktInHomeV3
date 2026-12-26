package com.doubleclick.marktinhome.importer;

import com.doubleclick.marktinhome.support.ApiTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.*;

class ImportIdempotencyTest extends ApiTestBase {

    @Autowired JdbcTemplate jdbc;
    @Autowired FirebaseImporter importer;

    /** {@code count(*)} of every table in the schema (V1), by name. */
    private Map<String, Integer> counts() {
        List<String> tables = jdbc.queryForList("SELECT table_name FROM information_schema.tables "
                + "WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE' "
                + "AND table_name <> 'flyway_schema_history'", String.class);
        Map<String, Integer> counts = new TreeMap<>();
        tables.forEach(t -> counts.put(t, jdbc.queryForObject("SELECT count(*) FROM `" + t + "`", Integer.class)));
        return counts;
    }

    @Test
    void secondRunChangesNothing() throws Exception {
        ImportReport first = importer.run(CatalogImportTest.fixture());
        Map<String, Integer> afterFirst = counts();
        List<Long> messageIds = jdbc.queryForList("SELECT id FROM messages ORDER BY id", Long.class);

        ImportReport second = importer.run(CatalogImportTest.fixture());

        assertEquals(afterFirst, counts());
        assertEquals(first.skipped(), second.skipped());
        assertEquals(messageIds, jdbc.queryForList("SELECT id FROM messages ORDER BY id", Long.class));
        // the social tables are really covered, not empty on both runs
        for (String table : List.of("orders", "order_items", "conversations", "messages", "conversation_reads",
                "community_groups", "posts", "post_media", "post_reactions", "post_comments", "comment_likes")) {
            assertTrue(afterFirst.get(table) > 0, table);
        }
        assertEquals(10, afterFirst.get("messages"));
        assertEquals(3, afterFirst.get("post_media"));
    }
}
