package com.doubleclick.marktinhome.common;

import com.doubleclick.marktinhome.order.Order;
import com.doubleclick.marktinhome.order.OrderRepository;
import com.doubleclick.marktinhome.support.ApiTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SchemaIT extends ApiTestBase {

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    OrderRepository orders;

    @Test
    void allTablesExist() {
        List<String> tables = jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = DATABASE()", String.class);
        assertThat(tables).contains("users", "device_tokens", "access_tokens", "password_reset_codes",
                "parent_categories", "child_categories", "trademarks", "products", "product_images",
                "product_colors", "product_sizes", "product_ratings", "product_comments", "favorites",
                "recent_searches", "advertisements", "cart_items", "orders", "order_items", "conversations",
                "conversation_reads", "messages", "stories", "community_groups", "posts", "post_media",
                "post_reactions", "post_comments", "comment_likes", "uploads");
    }

    /** Runs an INSERT and returns the generated id. */
    private long insert(String sql, Object... args) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) {
                ps.setObject(i + 1, args[i]);
            }
            return ps;
        }, keys);
        return keys.getKey().longValue();
    }

    private long seedUser(String email) {
        return insert("INSERT INTO users(name, email) VALUES ('A', ?)", email);
    }

    private long seedChildCategory() {
        long parent = insert("INSERT INTO parent_categories(name) VALUES ('P')");
        return insert("INSERT INTO child_categories(parent_id, name) VALUES (?, 'C')", parent);
    }

    private long seedProduct() {
        long user = seedUser("a@x.com");
        long child = seedChildCategory();
        return insert("INSERT INTO products(seller_id, child_category_id, name, price, last_price, product_condition) "
                + "VALUES (?, ?, 'N', 10, 10, 'NEW')", user, child);
    }

    @Test
    void cartLineIsUnique() {
        long product = seedProduct();
        long user = jdbc.queryForObject("SELECT id FROM users", Long.class);
        String sql = "INSERT INTO cart_items(user_id, product_id, quantity) VALUES (?, ?, 1)";
        jdbc.update(sql, user, product);
        assertThatThrownBy(() -> jdbc.update(sql, user, product))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void cartVariantKeyIsCaseSensitive() {
        long product = seedProduct();
        long user = jdbc.queryForObject("SELECT id FROM users", Long.class);
        String sql = "INSERT INTO cart_items(user_id, product_id, quantity, color) VALUES (?, ?, 1, ?)";
        jdbc.update(sql, user, product, "Red");
        jdbc.update(sql, user, product, "red");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cart_items", Long.class)).isEqualTo(2L);
    }

    @Test
    void ratingOutOfRangeRejected() {
        long product = seedProduct();
        long user = jdbc.queryForObject("SELECT id FROM users", Long.class);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO product_ratings(product_id, user_id, stars) VALUES (?, ?, 6)", product, user))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void instantRoundTripsInUtc() {
        Instant t = Instant.parse("2026-01-31T21:30:00.123456Z");
        long buyer = seedUser("buyer@x.com");
        long seller = seedUser("seller@x.com");
        Order o = new Order();
        o.setBuyerId(buyer);
        o.setSellerId(seller);
        o.setRecipientName("R");
        o.setPhone("1");
        o.setAddress("Street");
        o.setTotal(new BigDecimal("10.00"));
        o.setCreatedAt(t);
        long id = orders.saveAndFlush(o).getId();

        assertThat(orders.findById(id).orElseThrow().getCreatedAt()).isEqualTo(t);
        // The column holds the UTC wall-clock time, whatever the JVM's zone is.
        LocalDateTime stored = jdbc.queryForObject("SELECT created_at FROM orders WHERE id = ?",
                LocalDateTime.class, id);
        assertThat(stored).isEqualTo(LocalDateTime.ofInstant(t, ZoneOffset.UTC));
    }

    @Test
    void emailUniqueIgnoresCase() {
        seedUser("Bob@X.com");
        assertThatThrownBy(() -> seedUser("bob@x.com"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void legacyIdsAreCaseSensitive() {
        long user = seedUser("a@x.com");
        long child = seedChildCategory();
        String sql = "INSERT INTO products(legacy_id, seller_id, child_category_id, name, price, last_price, "
                + "product_condition) VALUES (?, ?, ?, 'N', 10, 10, 'NEW')";
        insert(sql, "-Nab", user, child);
        insert(sql, "-NAB", user, child);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM products", Long.class)).isEqualTo(2L);
    }

    @Test
    void accentsAndEmojiStayDistinctInUniqueNames() {
        insert("INSERT INTO trademarks(name) VALUES (?)", "🍎");
        insert("INSERT INTO trademarks(name) VALUES (?)", "🍌");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM trademarks", Long.class)).isEqualTo(2L);
        // utf8mb4_unicode_520_ci is accent-insensitive ("Café" = "Cafe"); only emoji are kept apart.
        insert("INSERT INTO trademarks(name) VALUES (?)", "Café");
        assertThatThrownBy(() -> insert("INSERT INTO trademarks(name) VALUES (?)", "CAFE"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
