package com.doubleclick.marktinhome.catalog;

import com.doubleclick.marktinhome.support.ApiTestBase;
import com.doubleclick.marktinhome.support.TestData;
import com.doubleclick.marktinhome.upload.Upload;
import com.doubleclick.marktinhome.upload.UploadRepository;
import com.doubleclick.marktinhome.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;

import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;
import static org.awaitility.Awaitility.await;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SellerProductIT extends ApiTestBase {

    @Autowired TestData data;
    @Autowired UserRepository users;
    @Autowired UploadRepository uploads;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;

    private ChildCategory cat;
    private int uploadCounter;

    @BeforeEach
    void category() {
        cat = data.child(data.parent("Parent", 1), "Child");
    }

    private long id(String email) {
        return users.findByEmailIgnoreCase(email).orElseThrow().getId();
    }

    private String upload(String email, String contentType) {
        String url = "http://localhost/files/" + (++uploadCounter) + ".bin";
        uploads.save(new Upload(id(email), url, contentType, 10L));
        return url;
    }

    private List<String> images(String email, int n) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < n; i++) out.add(upload(email, "image/png"));
        return out;
    }

    private Map<String, Object> body(List<String> images) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", "Shoe");
        m.put("descriptionHtml", "<p>Nice</p>");
        m.put("price", 80);
        m.put("lastPrice", 100);
        m.put("condition", "NEW");
        m.put("childCategoryId", cat.getId());
        m.put("images", images);
        return m;
    }

    private ResultActions create(String token, Map<String, Object> b) throws Exception {
        return mvc.perform(post("/api/v1/products").with(auth(token)).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(b)));
    }

    private ResultActions putProduct(String token, long id, Map<String, Object> b) throws Exception {
        return mvc.perform(put("/api/v1/products/" + id).with(auth(token)).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(b)));
    }

    private JsonNode data(ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString()).get("data");
    }

    private long createOk(String token, Map<String, Object> b) throws Exception {
        return data(create(token, b).andExpect(status().isOk())).get("id").asLong();
    }

    private JsonNode getJson(String url, String token) throws Exception {
        return json.readTree(mvc.perform(get(url).with(auth(token))).andReturn().getResponse().getContentAsString());
    }

    private void assert422(ResultActions r, String field) throws Exception {
        r.andExpect(status().isUnprocessableContent());
        JsonNode errors = data(r).get("errors");
        assertNotNull(errors.get(field), "expected error on " + field + " but got " + errors);
    }

    @Test
    void createProductRoundTrip() throws Exception {
        String a = register("a@x.com");
        List<String> imgs = images("a@x.com", 3);
        Map<String, Object> b = body(imgs);
        b.put("colors", List.of(Map.of("name", "Black", "hex", "#000000"), new HashMap<>(Map.of("name", "Blue"))));
        b.put("sizes", List.of("S", "M"));
        long id = createOk(a, b);

        JsonNode p = getJson("/api/v1/products/" + id, a).get("data");
        assertEquals(imgs, json.convertValue(p.get("images"), List.class));
        assertEquals(20.00, p.get("discount").asDouble(), 0.001);
        assertEquals(id("a@x.com"), p.get("seller").get("id").asLong());
        assertEquals("Child", p.get("childCategory").get("name").asString());
        assertEquals("Parent", p.get("parentCategory").get("name").asString());
        assertEquals("Black", p.get("colors").get(0).get("name").asString());
        assertTrue(p.get("colors").get(1).get("hex").isNull());
        assertEquals("S", p.get("sizes").get(0).asString());
        assertEquals("M", p.get("sizes").get(1).asString());
    }

    @Test
    void lastPriceDefaultsToPrice() throws Exception {
        String a = register("a@x.com");
        Map<String, Object> b = body(images("a@x.com", 1));
        b.remove("lastPrice");
        JsonNode p = data(create(a, b).andExpect(status().isOk()));
        assertEquals(p.get("price").asDouble(), p.get("lastPrice").asDouble(), 0.0001);
        assertEquals(0, p.get("discount").asDouble(), 0.0001);
    }

    @Test
    void descriptionHtmlIsCleaned() throws Exception {
        String a = register("a@x.com");
        Map<String, Object> b = body(images("a@x.com", 1));
        b.put("descriptionHtml", "<p onclick=\"x\">Hi <b>there</b><script>alert(1)</script>"
                + "<img src=x onerror=y><a href=\"http://e\">link</a></p>");
        JsonNode p = data(create(a, b).andExpect(status().isOk()));
        assertEquals("<p>Hi <b>there</b>link</p>".replaceAll("\\s+", ""),
                p.get("descriptionHtml").asString().replaceAll("\\s+", ""));
    }

    @Test
    void validationMessages() throws Exception {
        String a = register("a@x.com");
        List<String> one = images("a@x.com", 1);

        Map<String, Object> b = body(one);
        b.put("name", " ");
        assert422(create(a, b), "name");

        b = body(one);
        b.put("price", -1);
        assert422(create(a, b), "price");

        assert422(create(a, body(List.of())), "images");
        assert422(create(a, body(images("a@x.com", 11))), "images");

        b = body(one);
        b.put("childCategoryId", 99999);
        assert422(create(a, b), "childCategoryId");

        b = body(one);
        b.put("trademarkId", 99999);
        assert422(create(a, b), "trademarkId");

        b = body(one);
        b.put("colors", List.of(Map.of("name", "Black", "hex", "#000000"), Map.of("name", "Red", "hex", "#12")));
        ResultActions r = create(a, b).andExpect(status().isUnprocessableContent());
        boolean found = false;
        Iterator<String> names = data(r).get("errors").propertyNames().iterator();
        while (names.hasNext()) found |= names.next().startsWith("colors");
        assertTrue(found);

        b = body(one);
        b.put("condition", "BROKEN");
        assert422(create(a, b), "condition");

        b = body(one);
        b.put("sizes", List.of("M", "M"));
        assert422(create(a, b), "sizes");
    }

    @Test
    void imagesMustBeOwnUploads() throws Exception {
        String a = register("a@x.com");
        register("b@x.com");
        assert422(create(a, body(List.of(upload("b@x.com", "image/png")))), "images");
        assert422(create(a, body(List.of(upload("a@x.com", "application/pdf")))), "images");
    }

    @Test
    void onlySellerChangesProduct() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long id = createOk(a, body(images("a@x.com", 1)));
        Map<String, Object> edit = body(images("b@x.com", 1));
        edit.put("name", "Hacked");
        putProduct(b, id, edit).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Only the seller can change this product."));
        mvc.perform(delete("/api/v1/products/" + id).with(auth(b))).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Only the seller can change this product."));
        JsonNode p = getJson("/api/v1/products/" + id, a).get("data");
        assertEquals("Shoe", p.get("name").asString());
    }

    @Test
    void editReplacesListsAndKeepsRating() throws Exception {
        String a = register("a@x.com");
        String c = register("c@x.com");
        List<String> imgs = images("a@x.com", 2);
        Map<String, Object> b = body(imgs);
        b.put("sizes", List.of("S", "M"));
        long id = createOk(a, b);
        mvc.perform(post("/api/v1/products/" + id + "/rating").with(auth(c)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"stars\":4}")).andExpect(status().isOk());

        String fresh = upload("a@x.com", "image/jpeg");
        Map<String, Object> edit = body(List.of(imgs.get(1), fresh));
        edit.put("sizes", List.of("L"));
        edit.put("name", "Shoe 2");
        JsonNode p = data(putProduct(a, id, edit).andExpect(status().isOk()));
        assertEquals(List.of(imgs.get(1), fresh), json.convertValue(p.get("images"), List.class));
        assertEquals(List.of("L"), json.convertValue(p.get("sizes"), List.class));
        assertEquals("Shoe 2", p.get("name").asString());
        assertEquals(4.0, p.get("avgRating").asDouble(), 0.001);
        assertEquals(1, p.get("ratingCount").asInt());
        Map<String, Object> row = jdbc.queryForMap("select created_at, updated_at from products where id = ?", id);
        assertTrue(((java.sql.Timestamp) row.get("updated_at")).after((java.sql.Timestamp) row.get("created_at")));
    }

    @Test
    void editReportsTheCallersRealFavouriteState() throws Exception {
        String a = register("a@x.com");
        List<String> imgs = images("a@x.com", 1);
        JsonNode created = data(create(a, body(imgs)).andExpect(status().isOk()));
        assertFalse(created.get("isFavorite").asBoolean());
        long id = created.get("id").asLong();
        jdbc.update("insert into favorites (user_id, product_id) values (?, ?)", id("a@x.com"), id);
        JsonNode edited = data(putProduct(a, id, body(imgs)).andExpect(status().isOk()));
        assertTrue(edited.get("isFavorite").asBoolean());
    }

    @Test
    void sameImageTwiceIs422() throws Exception {
        String a = register("a@x.com");
        String one = upload("a@x.com", "image/png");
        ResultActions r = create(a, body(List.of(one, one)));
        assert422(r, "images");
        assertEquals("Each photo can only be added once.", json.readTree(
                r.andReturn().getResponse().getContentAsString()).get("data").get("errors").get("images").get(0).asString());
    }

    @Test
    void editKeepsLegacyImageUrl() throws Exception {
        String a = register("a@x.com");
        long id = createOk(a, body(images("a@x.com", 1)));
        String legacy = "https://firebasestorage.example/x.jpg";
        jdbc.update("delete from product_images where product_id = ?", id);
        jdbc.update("insert into product_images (product_id, url, position) values (?, ?, 0)", id, legacy);
        putProduct(a, id, body(List.of(legacy))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.images[0]").value(legacy));
    }

    @Test
    void deletedProductLeavesOrdersIntactAndVanishes() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long id = createOk(a, body(images("a@x.com", 1)));
        mvc.perform(post("/api/v1/cart").with(auth(b)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":" + id + ",\"quantity\":1}")).andExpect(status().isOk());
        mvc.perform(post("/api/v1/orders/checkout").with(auth(b)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"recipientName\":\"Ann\",\"phone\":\"0100\",\"address\":\"Street 1\"}"))
                .andExpect(status().isOk());
        long orderId = jdbc.queryForObject("select id from orders", Long.class);
        mvc.perform(post("/api/v1/orders/" + orderId + "/accept").with(auth(a)));
        mvc.perform(post("/api/v1/cart").with(auth(b)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":" + id + ",\"quantity\":1}")).andExpect(status().isOk());
        mvc.perform(post("/api/v1/favorites/" + id).with(auth(b))).andExpect(status().isOk());

        mvc.perform(delete("/api/v1/products/" + id).with(auth(a))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data").doesNotExist());

        mvc.perform(get("/api/v1/products/" + id)).andExpect(status().isNotFound());
        assertEquals(0, getJson("/api/v1/products", b).get("data").size());
        assertEquals(0, getJson("/api/v1/products?query=Shoe", b).get("data").size());
        assertEquals(0, getJson("/api/v1/products?sort=top_deals", b).get("data").size());
        JsonNode home = getJson("/api/v1/home", b).get("data");
        assertEquals(0, home.get("sections").size());
        assertEquals(0, home.get("topDeals").size());
        assertEquals(0, getJson("/api/v1/cart", b).get("data").get("items").size());
        assertEquals(0, getJson("/api/v1/favorites", b).get("data").size());
        mvc.perform(post("/api/v1/favorites/" + id).with(auth(b))).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/products/" + id + "/rating").with(auth(b)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"stars\":3}")).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/cart").with(auth(b)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":" + id + ",\"quantity\":1}")).andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/products/" + id).with(auth(a))).andExpect(status().isNotFound());
        putProduct(a, id, body(images("a@x.com", 1))).andExpect(status().isNotFound());

        JsonNode orders = getJson("/api/v1/orders/mine", b).get("data");
        assertEquals(1, orders.size());
        assertEquals("Shoe", orders.get(0).get("items").get(0).get("name").asString());
    }

    @Test
    void checkoutRefusesDeletedProduct() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long id = createOk(a, body(images("a@x.com", 1)));
        mvc.perform(delete("/api/v1/products/" + id).with(auth(a))).andExpect(status().isOk());
        jdbc.update("insert into cart_items (user_id, product_id, quantity, color, size) values (?, ?, 1, '', '')",
                id("b@x.com"), id);
        mvc.perform(post("/api/v1/orders/checkout").with(auth(b)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"recipientName\":\"Ann\",\"phone\":\"0100\",\"address\":\"Street 1\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("A product in your cart is no longer for sale."));
        assertEquals(0, jdbc.queryForObject("select count(*) from orders", Integer.class));
    }

    @Test
    void myProductsListsOnlyMineLiveNewestFirst() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        Map<String, Object> m1 = body(images("a@x.com", 1));
        m1.put("name", "One");
        Map<String, Object> m2 = body(images("a@x.com", 1));
        m2.put("name", "Two");
        Map<String, Object> m3 = body(images("a@x.com", 1));
        m3.put("name", "Three");
        createOk(a, m1);
        long two = createOk(a, m2);
        createOk(a, m3);
        createOk(b, body(images("b@x.com", 1)));
        mvc.perform(delete("/api/v1/products/" + two).with(auth(a))).andExpect(status().isOk());

        JsonNode res = getJson("/api/v1/products/mine", a);
        assertEquals(2, res.get("data").size());
        assertEquals("Three", res.get("data").get(0).get("name").asString());
        assertEquals("One", res.get("data").get(1).get("name").asString());
        assertEquals(2, res.get("meta").get("total").asInt());
        assertTrue(res.get("data").get(0).get("imageUrl").asString().startsWith("http"));
    }

    @Test
    void sellingNeedsAuth() throws Exception {
        mvc.perform(post("/api/v1/products").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/products/mine")).andExpect(status().isUnauthorized());
    }

    @Test
    void cartAddWaitingBehindSellerDeleteAnswers404AndLeavesNoCartRow() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long id = createOk(a, body(images("a@x.com", 1)));
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<MvcResult> add = tx.execute(status -> {
                // What the seller's delete does, still uncommitted: row lock, cart rows gone, deleted_at set.
                jdbc.update("update products set deleted_at = now() where id = ?", id);
                jdbc.update("delete from cart_items where product_id = ?", id);
                Future<MvcResult> f = pool.submit(() -> mvc.perform(post("/api/v1/cart").with(auth(b))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + id + ",\"quantity\":1}")).andReturn());
                // The add must be queued behind our row lock (LOCK IN SHARE MODE on the product).
                await().atMost(10, TimeUnit.SECONDS).until(() -> jdbc.queryForObject(
                        "select count(*) from information_schema.INNODB_TRX where trx_state = 'LOCK WAIT' "
                                + "and trx_query like '%from products%'", Integer.class) > 0);
                return f;
            });
            MvcResult res = add.get(30, TimeUnit.SECONDS);
            assertEquals(404, res.getResponse().getStatus(), res.getResponse().getContentAsString());
            assertEquals(0, jdbc.queryForObject("select count(*) from cart_items", Integer.class));
        } finally {
            pool.shutdown();
        }
    }
}
