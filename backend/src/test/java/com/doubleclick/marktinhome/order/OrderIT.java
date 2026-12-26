package com.doubleclick.marktinhome.order;

import com.doubleclick.marktinhome.catalog.ChildCategory;
import com.doubleclick.marktinhome.catalog.Product;
import com.doubleclick.marktinhome.catalog.ProductRepository;
import com.doubleclick.marktinhome.support.ApiTestBase;
import com.doubleclick.marktinhome.support.TestData;
import com.doubleclick.marktinhome.user.User;
import com.doubleclick.marktinhome.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OrderIT extends ApiTestBase {

    @Autowired TestData data;
    @Autowired UserRepository users;
    @Autowired ProductRepository products;
    @Autowired JdbcTemplate jdbc;

    private static final String CHECKOUT = "{\"recipientName\":\"Ann\",\"phone\":\"0100\",\"address\":\"Street 1\"}";

    private ChildCategory cat;

    private String sellerToken(String email) throws Exception {
        return register(email);
    }

    private User user(String email) {
        return users.findByEmailIgnoreCase(email).orElseThrow();
    }

    private Product product(String sellerEmail, String name, String price) {
        if (cat == null) cat = data.child(data.parent("P", 1), "C");
        return data.product(user(sellerEmail), cat, name, price, 0);
    }

    private void addToCart(String token, Product p, int qty) throws Exception {
        mvc.perform(post("/api/v1/cart").with(auth(token)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + p.getId() + ",\"quantity\":" + qty + "}"))
                .andExpect(status().isOk());
    }

    private ResultActions checkout(String token, String body) throws Exception {
        return mvc.perform(post("/api/v1/orders/checkout").with(auth(token))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void checkoutSplitsBySellerAndEmptiesCart() throws Exception {
        sellerToken("a@x.com");
        sellerToken("b@x.com");
        String buyer = register("buyer@x.com");
        Product a1 = product("a@x.com", "A1", "10.00");
        Product a2 = product("a@x.com", "A2", "5.50");
        Product b1 = product("b@x.com", "B1", "20.00");
        addToCart(buyer, a1, 2);
        addToCart(buyer, a2, 1);
        addToCart(buyer, b1, 1);

        checkout(buyer, CHECKOUT)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].status").value("PENDING"))
                .andExpect(jsonPath("$.data[0].seller.id").value(user("a@x.com").getId()))
                .andExpect(jsonPath("$.data[0].buyer.id").value(user("buyer@x.com").getId()))
                .andExpect(jsonPath("$.data[0].items.length()").value(2))
                .andExpect(jsonPath("$.data[0].total").value(25.5))
                .andExpect(jsonPath("$.data[0].items[0].lineTotal").value(20.0))
                .andExpect(jsonPath("$.data[0].items[0].name").value("A1"))
                .andExpect(jsonPath("$.data[0].decidedAt").doesNotExist())
                .andExpect(jsonPath("$.data[1].status").value("PENDING"))
                .andExpect(jsonPath("$.data[1].items.length()").value(1))
                .andExpect(jsonPath("$.data[1].total").value(20.0));
        mvc.perform(get("/api/v1/cart").with(auth(buyer)))
                .andExpect(jsonPath("$.data.items.length()").value(0));
    }

    @Test
    void totalsSerializeWithTwoDecimals() throws Exception {
        sellerToken("a@x.com");
        String buyer = register("buyer@x.com");
        addToCart(buyer, product("a@x.com", "A1", "100.00"), 1);
        String body = checkout(buyer, CHECKOUT).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertTrue(body.contains("\"total\":100.00"), body);
        org.junit.jupiter.api.Assertions.assertTrue(body.contains("\"unitPrice\":100.00"), body);
    }

    @Test
    void orderKeepsPriceAtCheckout() throws Exception {
        sellerToken("a@x.com");
        String buyer = register("buyer@x.com");
        Product p = product("a@x.com", "A1", "100.00");
        addToCart(buyer, p, 1);
        checkout(buyer, CHECKOUT).andExpect(status().isOk());
        Product fresh = products.findById(p.getId()).orElseThrow();
        fresh.setPrice(new BigDecimal("150.00"));
        products.save(fresh);
        mvc.perform(get("/api/v1/orders/mine").with(auth(buyer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].items[0].unitPrice").value(100.0))
                .andExpect(jsonPath("$.data[0].total").value(100.0))
                .andExpect(jsonPath("$.meta.total").value(1));
    }

    @Test
    void oversizedOrderTotalIs422AndChangesNothing() throws Exception {
        sellerToken("a@x.com");
        String buyer = register("buyer@x.com");
        Product p = product("a@x.com", "Gold", "9000000000.00");
        addToCart(buyer, p, 2);
        checkout(buyer, CHECKOUT)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.cart[0]")
                        .value("This order is too large. Lower the quantities and try again."));
        assertEquals(0, jdbc.queryForObject("select count(*) from orders", Integer.class));
        mvc.perform(get("/api/v1/cart").with(auth(buyer)))
                .andExpect(jsonPath("$.data.items.length()").value(1));
    }

    @Test
    void staleVariantAtCheckoutIs422AndCartLineStaysListed() throws Exception {
        sellerToken("a@x.com");
        String buyer = register("buyer@x.com");
        Product p = product("a@x.com", "Shirt", "10.00");
        data.colorAndSize(p, "Red", "#f00", "M");
        mvc.perform(post("/api/v1/cart").with(auth(buyer)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + p.getId() + ",\"quantity\":1,\"color\":\"Red\",\"size\":\"M\"}"))
                .andExpect(status().isOk());
        jdbc.update("delete from product_sizes where product_id = ?", p.getId());
        jdbc.update("insert into product_sizes (product_id, label, position) values (?, 'L', 0)", p.getId());
        checkout(buyer, CHECKOUT)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.cart[0]").value("Shirt is no longer available in that colour or size. "
                        + "Remove it from your cart and add it again."));
        assertEquals(0, jdbc.queryForObject("select count(*) from orders", Integer.class));
        mvc.perform(get("/api/v1/cart").with(auth(buyer)))
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].size").value("M"));
        // A stale colour is refused the same way.
        jdbc.update("delete from product_colors where product_id = ?", p.getId());
        jdbc.update("insert into product_sizes (product_id, label, position) values (?, 'M', 1)", p.getId());
        jdbc.update("insert into product_colors (product_id, name, hex, position) values (?, 'Blue', '#00f', 0)", p.getId());
        checkout(buyer, CHECKOUT).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.cart").exists());
    }

    @Test
    void emptyCartIs422() throws Exception {
        String buyer = register("buyer@x.com");
        checkout(buyer, CHECKOUT)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.cart[0]").value("Your cart is empty."));
    }

    @Test
    void sellerSeesIncomingAndAccepts() throws Exception {
        String seller = sellerToken("a@x.com");
        String buyer = register("buyer@x.com");
        addToCart(buyer, product("a@x.com", "A1", "10.00"), 1);
        long id = json.readTree(checkout(buyer, CHECKOUT).andReturn().getResponse().getContentAsString())
                .get("data").get(0).get("id").asLong();

        mvc.perform(get("/api/v1/orders/incoming?status=PENDING").with(auth(seller)))
                .andExpect(jsonPath("$.data.length()").value(1));
        mvc.perform(post("/api/v1/orders/" + id + "/accept").with(auth(seller)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.data.decidedAt").isNotEmpty());
        mvc.perform(get("/api/v1/orders/incoming?status=PENDING").with(auth(seller)))
                .andExpect(jsonPath("$.data.length()").value(0));
        mvc.perform(get("/api/v1/orders/incoming").with(auth(seller)))
                .andExpect(jsonPath("$.data.length()").value(1));
        mvc.perform(get("/api/v1/orders/incoming?status=BOGUS").with(auth(seller)))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void sellerCanCancel() throws Exception {
        String seller = sellerToken("a@x.com");
        String buyer = register("buyer@x.com");
        addToCart(buyer, product("a@x.com", "A1", "10.00"), 1);
        long id = json.readTree(checkout(buyer, CHECKOUT).andReturn().getResponse().getContentAsString())
                .get("data").get(0).get("id").asLong();
        mvc.perform(post("/api/v1/orders/" + id + "/cancel").with(auth(seller)))
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
    }

    @Test
    void acceptingTwiceIs409() throws Exception {
        String seller = sellerToken("a@x.com");
        String buyer = register("buyer@x.com");
        addToCart(buyer, product("a@x.com", "A1", "10.00"), 1);
        long id = json.readTree(checkout(buyer, CHECKOUT).andReturn().getResponse().getContentAsString())
                .get("data").get(0).get("id").asLong();
        mvc.perform(post("/api/v1/orders/" + id + "/accept").with(auth(seller))).andExpect(status().isOk());
        mvc.perform(post("/api/v1/orders/" + id + "/accept").with(auth(seller)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("This order was already handled."));
        mvc.perform(post("/api/v1/orders/" + id + "/cancel").with(auth(seller)))
                .andExpect(status().isConflict());
    }

    @Test
    void otherUserCannotSeeOrDecideOrder() throws Exception {
        String sellerA = sellerToken("a@x.com");
        String sellerB = sellerToken("b@x.com");
        String buyer = register("buyer@x.com");
        addToCart(buyer, product("a@x.com", "A1", "10.00"), 1);
        long id = json.readTree(checkout(buyer, CHECKOUT).andReturn().getResponse().getContentAsString())
                .get("data").get(0).get("id").asLong();
        mvc.perform(post("/api/v1/orders/" + id + "/accept").with(auth(buyer)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Order not found."));
        mvc.perform(post("/api/v1/orders/" + id + "/accept").with(auth(sellerB))).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/orders/999999/accept").with(auth(sellerA))).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/orders/incoming").with(auth(sellerB)))
                .andExpect(jsonPath("$.data.length()").value(0));
        mvc.perform(get("/api/v1/orders/mine").with(auth(sellerA)))
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void halfLocationIs422() throws Exception {
        sellerToken("a@x.com");
        String buyer = register("buyer@x.com");
        addToCart(buyer, product("a@x.com", "A1", "10.00"), 1);
        checkout(buyer, "{\"recipientName\":\"Ann\",\"phone\":\"0100\",\"address\":\"S\",\"latitude\":10.5}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.latitude").exists());
        checkout(buyer, "{\"recipientName\":\"Ann\",\"phone\":\"0100\",\"address\":\"S\",\"latitude\":91,\"longitude\":1}")
                .andExpect(status().isUnprocessableContent());
        checkout(buyer, "{\"recipientName\":\"Ann\",\"phone\":\"0100\",\"address\":\"S\",\"latitude\":10.5,\"longitude\":30.25}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].latitude").value(10.5))
                .andExpect(jsonPath("$.data[0].longitude").value(30.25));
    }

    @Test
    void concurrentCheckoutsCreateOrdersOnce() throws Exception {
        sellerToken("a@x.com");
        sellerToken("b@x.com");
        String buyer = register("buyer@x.com");
        addToCart(buyer, product("a@x.com", "A1", "10.00"), 1);
        addToCart(buyer, product("b@x.com", "B1", "10.00"), 1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            results.add(pool.submit(() -> {
                go.await();
                return checkout(buyer, CHECKOUT).andReturn().getResponse().getStatus();
            }));
        }
        go.countDown();
        List<Integer> codes = new ArrayList<>();
        for (Future<Integer> f : results) codes.add(f.get(30, TimeUnit.SECONDS));
        pool.shutdown();
        assertEquals(1, codes.stream().filter(c -> c == 200).count(), codes.toString());
        assertEquals(1, codes.stream().filter(c -> c == 422).count(), codes.toString());
        assertEquals(2, jdbc.queryForObject("select count(*) from orders", Integer.class));
        assertEquals(2, jdbc.queryForObject("select count(*) from order_items", Integer.class));
    }

    @Test
    void concurrentAcceptsOneWins() throws Exception {
        String seller = sellerToken("a@x.com");
        String buyer = register("buyer@x.com");
        addToCart(buyer, product("a@x.com", "A1", "10.00"), 1);
        long id = json.readTree(checkout(buyer, CHECKOUT).andReturn().getResponse().getContentAsString())
                .get("data").get(0).get("id").asLong();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        String[] actions = {"accept", "cancel"};
        for (String a : actions) {
            results.add(pool.submit(() -> {
                go.await();
                return mvc.perform(post("/api/v1/orders/" + id + "/" + a).with(auth(seller)))
                        .andReturn().getResponse().getStatus();
            }));
        }
        go.countDown();
        List<Integer> codes = new ArrayList<>();
        for (Future<Integer> f : results) codes.add(f.get(30, TimeUnit.SECONDS));
        pool.shutdown();
        assertEquals(1, codes.stream().filter(c -> c == 200).count(), codes.toString());
        assertEquals(1, codes.stream().filter(c -> c == 409).count(), codes.toString());
    }

    @Test
    void authRequired() throws Exception {
        mvc.perform(get("/api/v1/orders/mine")).andExpect(status().isUnauthorized());
    }

    @Test
    void timestampsAreStableMillisecondIsoAcrossReload() throws Exception {
        sellerToken("a@x.com");
        String buyer = register("buyer@x.com");
        addToCart(buyer, product("a@x.com", "A1", "10.00"), 1);
        String created = json.readTree(checkout(buyer, CHECKOUT).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString()).get("data").get(0).get("createdAt").asString();
        String reloaded = json.readTree(mvc.perform(get("/api/v1/orders/mine").with(auth(buyer)))
                .andReturn().getResponse().getContentAsString()).get("data").get(0).get("createdAt").asString();
        assertEquals(created, reloaded);
        org.junit.jupiter.api.Assertions.assertTrue(
                created.matches("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d{3}Z$"), created);
    }
}
