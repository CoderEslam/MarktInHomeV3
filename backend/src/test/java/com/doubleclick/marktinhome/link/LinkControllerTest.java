package com.doubleclick.marktinhome.link;

import com.doubleclick.marktinhome.support.ApiTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LinkControllerTest extends ApiTestBase {

    @Autowired JdbcTemplate jdbc;

    private long uid;
    private long productId;
    private long groupId;
    private long postId;

    /** Runs an INSERT and returns its generated id; MySQL has no INSERT ... RETURNING. */
    private long insert(String sql, Object... args) {
        org.springframework.jdbc.support.GeneratedKeyHolder keys = new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(con -> {
            java.sql.PreparedStatement ps = con.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) {
                ps.setObject(i + 1, args[i]);
            }
            return ps;
        }, keys);
        return keys.getKey().longValue();
    }

    private void seed() {
        long parent = insert("insert into parent_categories (name) values ('P')");
        long child = insert("insert into child_categories (parent_id, name) values (?, 'C')", parent);
        uid = jdbc.queryForObject("select id from users where email = 'a@x.com'", Long.class);
        jdbc.update("update users set legacy_id = 'uidA' where id = ?", uid);
        productId = insert("insert into products (legacy_id, seller_id, child_category_id, name, "
                + "price, last_price, product_condition) values ('-NprodKey123', ?, ?, 'P', 10, 10, 'NEW')",
                uid, child);
        groupId = insert("insert into community_groups (legacy_id, owner_id, name) "
                + "values ('uidA:1650000000000', ?, 'G')", uid);
        postId = insert("insert into posts (legacy_id, group_id, author_id, body) "
                + "values ('-Npost:1650000000001', ?, ?, 'hi')", groupId, uid);
    }

    private void expectId(String token, String kind, String key, String outKind, long id) throws Exception {
        mvc.perform(get("/api/v1/links/" + kind + "/" + key).with(auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.kind").value(outKind))
                .andExpect(jsonPath("$.data.id").value(id));
    }

    @Test
    void legacyKeysResolve() throws Exception {
        String t = register("a@x.com");
        seed();
        expectId(t, "PRODUCT", "-NprodKey123", "product", productId);
        expectId(t, "group", "uidA:1650000000000", "group", groupId);
        expectId(t, "post", "-Npost:1650000000001", "post", postId);
        expectId(t, "user", "uidA", "user", uid);
    }

    @Test
    void numericKeysResolve() throws Exception {
        String t = register("a@x.com");
        seed();
        expectId(t, "product", String.valueOf(productId), "product", productId);
        expectId(t, "group", String.valueOf(groupId), "group", groupId);
        expectId(t, "post", String.valueOf(postId), "post", postId);
        expectId(t, "user", String.valueOf(uid), "user", uid);
    }

    @Test
    void deletedProductLinkIs404() throws Exception {
        String t = register("a@x.com");
        seed();
        jdbc.update("update products set deleted_at = now() where id = ?", productId);
        mvc.perform(get("/api/v1/links/product/-NprodKey123").with(auth(t)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("This link doesn't point to anything in MarktInHome."));
        mvc.perform(get("/api/v1/links/product/" + productId).with(auth(t)))
                .andExpect(status().isNotFound());
    }

    @Test
    void unknownKindIs422() throws Exception {
        String t = register("a@x.com");
        mvc.perform(get("/api/v1/links/order/1").with(auth(t)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.kind[0]").value("Unknown link type."));
    }

    @Test
    void missingIs404() throws Exception {
        String t = register("a@x.com");
        mvc.perform(get("/api/v1/links/group/nope").with(auth(t)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("This link doesn't point to anything in MarktInHome."));
    }

    @Test
    void linksNeedSignIn() throws Exception {
        mvc.perform(get("/api/v1/links/group/nope")).andExpect(status().isUnauthorized());
    }
}
