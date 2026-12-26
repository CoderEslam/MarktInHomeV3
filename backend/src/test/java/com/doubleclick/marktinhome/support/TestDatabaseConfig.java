package com.doubleclick.marktinhome.support;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import javax.sql.DataSource;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HexFormat;

/**
 * Gives every Spring test context its own throwaway database, {@code mih_test_<12 hex>}, in the XAMPP MariaDB
 * named by {@code TEST_DATASOURCE_*} (environment, backend/.env, or the XAMPP defaults below). Flyway builds the
 * schema in it, and it is dropped when the context closes.
 */
@Configuration
@Profile("test")
public class TestDatabaseConfig {

    static final String NOT_RUNNING = "Start MySQL in XAMPP (localhost:3306) before running the tests.";

    /** Holds the database's name; destroying the bean (after the DataSource closes) drops the database. */
    public static final class TestDatabase implements AutoCloseable {
        private final String serverUrl;
        private final String query;
        private final String username;
        private final String password;
        private final String name;

        TestDatabase(String url, String username, String password) {
            int q = url.indexOf('?');
            String base = q < 0 ? url : url.substring(0, q);
            this.serverUrl = base.endsWith("/") ? base : base + "/";
            this.query = q < 0 ? "" : url.substring(q);
            this.username = username;
            this.password = password;
            byte[] bytes = new byte[6];
            new SecureRandom().nextBytes(bytes);
            this.name = "mih_test_" + HexFormat.of().formatHex(bytes);
            execute("CREATE DATABASE `" + name + "` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
        }

        public String name() {
            return name;
        }

        String jdbcUrl() {
            return serverUrl + name + query;
        }

        private void execute(String sql) {
            try (Connection c = DriverManager.getConnection(serverUrl + query, username, password);
                 Statement s = c.createStatement()) {
                s.execute(sql);
            } catch (SQLException e) {
                throw new IllegalStateException(NOT_RUNNING + " (" + e.getMessage() + ")", e);
            }
        }

        @Override
        public void close() {
            execute("DROP DATABASE IF EXISTS `" + name + "`");
        }
    }

    @Bean(destroyMethod = "close")
    TestDatabase testDatabase(
            @Value("${TEST_DATASOURCE_URL:jdbc:mariadb://localhost:3306/}") String url,
            @Value("${TEST_DATASOURCE_USERNAME:root}") String username,
            @Value("${TEST_DATASOURCE_PASSWORD:}") String password) {
        return new TestDatabase(url, username, password);
    }

    @Bean(destroyMethod = "close")
    DataSource dataSource(TestDatabase db,
                          @Value("${TEST_DATASOURCE_USERNAME:root}") String username,
                          @Value("${TEST_DATASOURCE_PASSWORD:}") String password) {
        HikariConfig config = new HikariConfig();
        config.setPoolName("test-" + db.name());
        config.setJdbcUrl(db.jdbcUrl());
        config.setUsername(username);
        config.setPassword(password);
        // Same session zone as application.yml's spring.datasource.hikari.connection-init-sql.
        config.setConnectionInitSql("SET time_zone = '+00:00'");
        // Several cached test contexts live at once; don't let their idle pools exhaust max_connections (151).
        config.setMaximumPoolSize(20);
        config.setMinimumIdle(0);
        config.setIdleTimeout(10_000);
        return new HikariDataSource(config);
    }
}
