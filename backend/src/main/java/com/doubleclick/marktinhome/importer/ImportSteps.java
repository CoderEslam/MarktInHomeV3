package com.doubleclick.marktinhome.importer;

import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;

import javax.sql.DataSource;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * The record loop every import step uses: one transaction per step, one savepoint per record, and a failed
 * record becomes a skip with a reason instead of stopping the import.
 */
@Component
public class ImportSteps {

    /** Thrown by a mapping to skip its record with a readable reason. */
    public static final class SkipRecord extends RuntimeException {
        public SkipRecord(String reason) {
            super(reason, null, false, false);
        }
    }

    private final TransactionTemplate step;
    private final TransactionTemplate record;

    /**
     * The importer writes with {@code JdbcTemplate} only, so it uses its own JDBC transaction manager on the same
     * data source: that one supports savepoints, without changing the application's JPA transaction manager.
     */
    public ImportSteps(DataSource dataSource) {
        DataSourceTransactionManager txManager = new DataSourceTransactionManager(dataSource);
        this.step = new TransactionTemplate(txManager);
        this.record = new TransactionTemplate(txManager);
        this.record.setPropagationBehavior(TransactionDefinition.PROPAGATION_NESTED);
    }

    /** Runs one step in its own transaction, so a crash later in the file leaves this step committed. */
    public void step(Runnable body) {
        step.executeWithoutResult(s -> body.run());
    }

    /** Maps one record inside a savepoint. On failure the record's rows and counts are rolled back and it is skipped. */
    public void record(ImportReport report, String path, Runnable mapping) {
        Map<String, Integer> mark = report.mark();
        try {
            record.executeWithoutResult(s -> mapping.run());
        } catch (SkipRecord e) {
            report.reset(mark);
            report.skip(path, e.getMessage());
        } catch (RuntimeException e) {
            report.reset(mark);
            report.skip(path, reason(e));
        }
    }

    /** Calls {@code each} for every field of {@code node}, or does nothing when it is missing or not an object. */
    public static void forEach(JsonNode node, BiConsumer<String, JsonNode> each) {
        if (node == null || !node.isObject()) {
            return;
        }
        for (Map.Entry<String, JsonNode> e : node.properties()) {
            each.accept(e.getKey(), e.getValue());
        }
    }

    /** The id for {@code key}, or a skip {@code "<what> <key> not found"}. */
    public static long require(Map<String, Long> ids, String what, String key) {
        Long id = key == null ? null : ids.get(key);
        if (id == null) {
            throw new SkipRecord(what + " " + (key == null ? "(missing)" : key) + " not found");
        }
        return id;
    }

    /**
     * Runs an {@code INSERT ... ON DUPLICATE KEY UPDATE id = LAST_INSERT_ID(id), ...} and returns the row's id,
     * new or existing. {@code LAST_INSERT_ID()} is per connection: this must run inside {@link #step}, where
     * {@code jdbc} uses the step transaction's connection for both statements.
     */
    public static long upsertId(JdbcTemplate jdbc, String sql, Object... args) {
        jdbc.update(sql, args);
        return lastInsertId(jdbc);
    }

    /** The id of the row the last INSERT on this connection wrote (see {@link #upsertId}). */
    public static long lastInsertId(JdbcTemplate jdbc) {
        Long id = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        if (id == null || id == 0) {
            throw new IllegalStateException("no insert id");
        }
        return id;
    }

    /** A time as the UTC wall-clock value a DATETIME(6) column holds, or null. */
    public static LocalDateTime utc(OffsetDateTime at) {
        return at == null ? null : at.withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }

    /** A readable reason for a failure: the exception class and the first line of its (root) message. */
    static String reason(RuntimeException e) {
        Throwable cause = e instanceof DataAccessException dae && dae.getMostSpecificCause() != null
                ? dae.getMostSpecificCause() : e;
        String message = cause.getMessage();
        String firstLine = message == null ? "" : message.lines().findFirst().orElse("").trim();
        String reason = "could not be imported (" + cause.getClass().getSimpleName()
                + (firstLine.isEmpty() ? "" : ": " + firstLine) + ")";
        return LegacyValues.cut(reason, 300);
    }
}
