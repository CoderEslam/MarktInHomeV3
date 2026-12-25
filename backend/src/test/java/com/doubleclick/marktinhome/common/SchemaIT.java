package com.doubleclick.marktinhome.common;

import com.doubleclick.marktinhome.support.ApiTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SchemaIT extends ApiTestBase {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void allTablesExist() {
        List<String> tables = jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'", String.class);
        assertThat(tables).contains("users", "device_tokens", "access_tokens", "password_reset_codes",
                "parent_categories", "child_categories", "trademarks", "products", "product_images",
                "product_colors", "product_sizes", "product_ratings", "product_comments", "favorites",
                "recent_searches", "advertisements", "cart_items", "orders", "order_items", "conversations",
                "conversation_reads", "messages", "stories", "groups", "posts", "post_media", "post_reactions",
                "post_comments", "comment_likes", "uploads");
    }

    private long seedProduct() {
        long user = jdbc.queryForObject(
                "INSERT INTO users(name, email) VALUES ('A', 'a@x.com') RETURNING id", Long.class);
        long parent = jdbc.queryForObject(
                "INSERT INTO parent_categories(name) VALUES ('P') RETURNING id", Long.class);
        long child = jdbc.queryForObject(
                "INSERT INTO child_categories(parent_id, name) VALUES (?, 'C') RETURNING id", Long.class, parent);
        return jdbc.queryForObject(
                "INSERT INTO products(seller_id, child_category_id, name, price, last_price, condition) "
                        + "VALUES (?, ?, 'N', 10, 10, 'NEW') RETURNING id", Long.class, user, child);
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
    void ratingOutOfRangeRejected() {
        long product = seedProduct();
        long user = jdbc.queryForObject("SELECT id FROM users", Long.class);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO product_ratings(product_id, user_id, stars) VALUES (?, ?, 6)", product, user))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
