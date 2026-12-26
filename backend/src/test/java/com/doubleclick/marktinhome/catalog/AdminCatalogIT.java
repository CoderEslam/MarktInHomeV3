package com.doubleclick.marktinhome.catalog;

import com.doubleclick.marktinhome.support.ApiTestBase;
import com.doubleclick.marktinhome.support.TestData;
import com.doubleclick.marktinhome.upload.Upload;
import com.doubleclick.marktinhome.upload.UploadRepository;
import com.doubleclick.marktinhome.user.User;
import com.doubleclick.marktinhome.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminCatalogIT extends ApiTestBase {

    @Autowired TestData data;
    @Autowired UserRepository users;
    @Autowired UploadRepository uploads;
    @Autowired ProductRepository products;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
    @Autowired org.springframework.transaction.support.TransactionTemplate tx;

    private int counter;

    private long id(String email) {
        return users.findByEmailIgnoreCase(email).orElseThrow().getId();
    }

    private String upload(String email) {
        String url = "http://localhost/files/" + (++counter) + ".png";
        uploads.save(new Upload(id(email), url, "image/png", 10L));
        return url;
    }

    private ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder b,
                               String token, Object body) throws Exception {
        if (token != null) b = b.with(auth(token));
        if (body != null) b = b.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        return mvc.perform(b);
    }

    private JsonNode data(ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString()).get("data");
    }

    private Map<String, Object> cat(String name, int sort, String image) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("imageUrl", image);
        m.put("sortOrder", sort);
        return m;
    }

    private Map<String, Object> sub(long parentId, String name) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("parentId", parentId);
        m.put("name", name);
        return m;
    }

    private JsonNode categories() throws Exception {
        return data(mvc.perform(get("/api/v1/categories")));
    }

    @Test
    void adminEndpointsNeedAdmin() throws Exception {
        register("boss@x.com");
        String user = register("u@x.com");
        for (String path : new String[]{"categories", "trademarks", "ads"}) {
            send(post("/api/v1/admin/" + path), user, Map.of("name", "X", "sortOrder", 0, "imageUrl", "u"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.message").value("Only admins can do this."));
            send(post("/api/v1/admin/" + path), null, Map.of("name", "X"))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void categoryCrud() throws Exception {
        String admin = register("boss@x.com");
        data.parent("Other", 5);
        String img = upload("boss@x.com");
        JsonNode toys = data(send(post("/api/v1/admin/categories"), admin, cat("Toys", 0, img))
                .andExpect(status().isOk()));
        long toysId = toys.get("id").asLong();
        assertEquals("Toys", categories().get(0).get("name").asString());

        send(put("/api/v1/admin/categories/" + toysId), admin, cat("Games", 0, img))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.name").value("Games"));
        assertEquals("Games", categories().get(0).get("name").asString());

        JsonNode lego = data(send(post("/api/v1/admin/child-categories"), admin, sub(toysId, "Lego"))
                .andExpect(status().isOk()));
        assertEquals("Lego", categories().get(0).get("children").get(0).get("name").asString());

        long otherId = categories().get(1).get("id").asLong();
        send(put("/api/v1/admin/child-categories/" + lego.get("id").asLong()), admin, sub(otherId, "Lego"))
                .andExpect(status().isOk());
        assertEquals(0, categories().get(0).get("children").size());
        assertEquals("Lego", categories().get(1).get("children").get(0).get("name").asString());

        send(post("/api/v1/admin/child-categories"), admin, sub(9999, "Nope"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.data.errors.parentId").exists());
    }

    @Test
    void categoryWithProductsCannotBeDeleted() throws Exception {
        String admin = register("boss@x.com");
        ParentCategory parent = data.parent("P", 1);
        ChildCategory used = data.child(parent, "Used");
        ChildCategory unused = data.child(parent, "Unused");
        User seller = data.user("s@x.com");
        Product p = data.product(seller, used, "Thing");
        String msg = "Move or delete this category's products first.";

        send(delete("/api/v1/admin/child-categories/" + used.getId()), admin, null)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.message").value(msg));
        send(delete("/api/v1/admin/categories/" + parent.getId()), admin, null)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.message").value(msg));
        assertEquals(2, categories().get(0).get("children").size());

        p.setDeletedAt(java.time.Instant.now());
        products.save(p);
        send(delete("/api/v1/admin/child-categories/" + used.getId()), admin, null)
                .andExpect(status().isConflict());
        send(delete("/api/v1/admin/categories/" + parent.getId()), admin, null)
                .andExpect(status().isConflict());

        send(delete("/api/v1/admin/child-categories/" + unused.getId()), admin, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").doesNotExist());
        assertEquals(1, categories().get(0).get("children").size());

        ParentCategory lone = data.parent("Lone", 9);
        data.child(lone, "A");
        data.child(lone, "B");
        send(delete("/api/v1/admin/categories/" + lone.getId()), admin, null).andExpect(status().isOk());
        assertEquals(1, categories().size());
    }

    @Test
    void productInsertRacingChildDeleteEndsAs409WithReadableMessage() throws Exception {
        String admin = register("boss@x.com");
        ChildCategory child = data.child(data.parent("P", 1), "Racy");
        long sellerId = data.user("s@x.com").getId();
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newSingleThreadExecutor();
        try {
            java.util.concurrent.Future<org.springframework.test.web.servlet.MvcResult> del = tx.execute(status -> {
                // A product insert still uncommitted: its FK check holds a shared lock on the sub-category row.
                jdbc.update("insert into products (seller_id, child_category_id, name, price, last_price, product_condition) "
                        + "values (?, ?, 'Racer', 1, 1, 'NEW')", sellerId, child.getId());
                java.util.concurrent.Future<org.springframework.test.web.servlet.MvcResult> f = pool.submit(() ->
                        mvc.perform(delete("/api/v1/admin/child-categories/" + child.getId()).with(auth(admin)))
                                .andReturn());
                // The delete's FOR UPDATE on the sub-category row waits on our shared lock until we commit.
                org.awaitility.Awaitility.await().atMost(10, java.util.concurrent.TimeUnit.SECONDS).until(() ->
                        jdbc.queryForObject("select count(*) from information_schema.INNODB_TRX "
                                + "where trx_state = 'LOCK WAIT' and trx_query like '%child_categories%'",
                                Integer.class) > 0);
                return f;
            });
            org.springframework.test.web.servlet.MvcResult res = del.get(30, java.util.concurrent.TimeUnit.SECONDS);
            assertEquals(409, res.getResponse().getStatus(), res.getResponse().getContentAsString());
            assertTrue(res.getResponse().getContentAsString().contains("Move or delete this category's products first."),
                    res.getResponse().getContentAsString());
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void validationMessagesAreReadable() throws Exception {
        String admin = register("boss@x.com");
        String longName = "x".repeat(101);
        send(post("/api/v1/admin/categories"), admin, Map.of("name", " ", "sortOrder", 10000))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.name[0]").value("Enter a name."))
                .andExpect(jsonPath("$.data.errors.sortOrder[0]").value("Choose a sort order from 0 to 9999."));
        send(post("/api/v1/admin/categories"), admin, Map.of("name", longName))
                .andExpect(jsonPath("$.data.errors.name[0]").value("Enter a name of up to 100 characters."))
                .andExpect(jsonPath("$.data.errors.sortOrder[0]").value("Choose a sort order from 0 to 9999."));
        send(post("/api/v1/admin/child-categories"), admin, Map.of("name", " "))
                .andExpect(jsonPath("$.data.errors.parentId[0]").value("Choose a parent category."))
                .andExpect(jsonPath("$.data.errors.name[0]").value("Enter a name."));
        send(post("/api/v1/admin/trademarks"), admin, Map.of("name", longName))
                .andExpect(jsonPath("$.data.errors.name[0]").value("Enter a name of up to 100 characters."));
        send(post("/api/v1/admin/ads"), admin, Map.of("text", "t".repeat(501)))
                .andExpect(jsonPath("$.data.errors.text[0]").value("Write up to 500 characters."))
                .andExpect(jsonPath("$.data.errors.imageUrl[0]").value("Add an image."));
        send(post("/api/v1/admin/ads"), admin, Map.of("imageUrl", "u".repeat(1025)))
                .andExpect(jsonPath("$.data.errors.imageUrl[0]").value("The image link is too long."));
    }

    @Test
    void trademarkCrudAndUniqueName() throws Exception {
        String admin = register("boss@x.com");
        long acme = data(send(post("/api/v1/admin/trademarks"), admin, Map.of("name", "Acme"))
                .andExpect(status().isOk())).get("id").asLong();
        send(post("/api/v1/admin/trademarks"), admin, Map.of("name", "acme"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("A trademark with this name already exists."));
        long other = data(send(post("/api/v1/admin/trademarks"), admin, Map.of("name", "Other"))
                .andExpect(status().isOk())).get("id").asLong();
        send(put("/api/v1/admin/trademarks/" + other), admin, Map.of("name", "ACME"))
                .andExpect(status().isConflict());
        send(put("/api/v1/admin/trademarks/" + acme), admin, Map.of("name", "ACME"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.name").value("ACME"));

        ChildCategory c = data.child(data.parent("P", 1), "C");
        Product p = data.product(data.user("s@x.com"), c, "Thing");
        p.setTrademarkId(acme);
        products.save(p);
        send(delete("/api/v1/admin/trademarks/" + acme), admin, null).andExpect(status().isOk());
        assertNull(products.findById(p.getId()).orElseThrow().getTrademarkId());
    }

    @Test
    void adCrud() throws Exception {
        String admin = register("boss@x.com");
        String img = upload("boss@x.com");
        long ad = data(send(post("/api/v1/admin/ads"), admin, Map.of("text", "Sale", "imageUrl", img))
                .andExpect(status().isOk())).get("id").asLong();
        assertEquals(id("boss@x.com"), jdbcCreatedBy(ad));
        assertEquals(1, data(mvc.perform(get("/api/v1/ads"))).size());
        send(put("/api/v1/admin/ads/" + ad), admin, Map.of("text", "Big sale", "imageUrl", img))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.text").value("Big sale"));
        assertEquals("Big sale", data(mvc.perform(get("/api/v1/ads"))).get(0).get("text").asString());
        send(delete("/api/v1/admin/ads/" + ad), admin, null).andExpect(status().isOk());
        assertEquals(0, data(mvc.perform(get("/api/v1/ads"))).size());
        send(post("/api/v1/admin/ads"), admin, Map.of("text", "x", "imageUrl", " "))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.data.errors.imageUrl").exists());
    }

    @Autowired AdvertisementRepository adRepo;

    private long jdbcCreatedBy(long adId) {
        return adRepo.findById(adId).orElseThrow().getCreatedBy();
    }

    @Test
    void adminImagesMustBeOwnUploads() throws Exception {
        String admin = register("boss@x.com");
        register("u@x.com");
        String theirs = upload("u@x.com");
        send(post("/api/v1/admin/ads"), admin, Map.of("imageUrl", theirs))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.data.errors.imageUrl").exists());
        send(post("/api/v1/admin/categories"), admin, cat("X", 0, theirs))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.data.errors.imageUrl").exists());
    }

    @Test
    void unknownIdsAre404() throws Exception {
        String admin = register("boss@x.com");
        Map<String, String> msgs = Map.of("categories", "Category not found.", "child-categories",
                "Sub-category not found.", "trademarks", "Trademark not found.", "ads", "Ad not found.");
        Map<String, Object> bodies = Map.of("categories", cat("X", 0, null), "child-categories",
                sub(1, "X"), "trademarks", Map.of("name", "X"), "ads", Map.of("imageUrl", "http://x/y"));
        data.parent("P", 1);
        for (var e : msgs.entrySet()) {
            send(put("/api/v1/admin/" + e.getKey() + "/9999"), admin, bodies.get(e.getKey()))
                    .andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value(e.getValue()));
            send(delete("/api/v1/admin/" + e.getKey() + "/9999"), admin, null)
                    .andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value(e.getValue()));
        }
    }
}
