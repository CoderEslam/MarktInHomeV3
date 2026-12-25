package com.doubleclick.marktinhome.cart;

import com.doubleclick.marktinhome.catalog.Product;
import com.doubleclick.marktinhome.support.ApiTestBase;
import com.doubleclick.marktinhome.support.TestData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertEquals;

class CartIT extends ApiTestBase {

    @Autowired TestData data;
    @Autowired com.doubleclick.marktinhome.user.UserRepository users;

    private Product product(String email, String price) {
        return data.product(data.user(email), data.child(data.parent("P", 1), "C"), "Thing", price, 0);
    }

    private String add(long productId, int qty, String color, String size) {
        StringBuilder b = new StringBuilder("{\"productId\":" + productId + ",\"quantity\":" + qty);
        if (color != null) b.append(",\"color\":\"").append(color).append('"');
        if (size != null) b.append(",\"size\":\"").append(size).append('"');
        return b.append('}').toString();
    }

    @Test
    void addingSameLineTwiceMergesQuantity() throws Exception {
        Product p = product("s@x.com", "10.00");
        String t = register("a@x.com");
        mvc.perform(post("/api/v1/cart").with(auth(t)).contentType(MediaType.APPLICATION_JSON).content(add(p.getId(), 1, null, null)))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/cart").with(auth(t)).contentType(MediaType.APPLICATION_JSON).content(add(p.getId(), 2, null, null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].quantity").value(3))
                .andExpect(jsonPath("$.data.items[0].product.id").value(p.getId()))
                .andExpect(jsonPath("$.data.count").value(3))
                .andExpect(jsonPath("$.data.total").value(30.0));
        mvc.perform(get("/api/v1/cart").with(auth(t)))
                .andExpect(jsonPath("$.data.items.length()").value(1));
    }

    @Test
    void quantityIsCappedAt99() throws Exception {
        Product p = product("s@x.com", "1.00");
        String t = register("a@x.com");
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/v1/cart").with(auth(t)).contentType(MediaType.APPLICATION_JSON).content(add(p.getId(), 60, null, null)))
                    .andExpect(status().isOk());
        }
        mvc.perform(get("/api/v1/cart").with(auth(t)))
                .andExpect(jsonPath("$.data.items[0].quantity").value(99));
    }

    @Test
    void concurrentAddsMergeWithoutErrors() throws Exception {
        Product p = product("s@x.com", "10.00");
        String t = register("a@x.com");
        ExecutorService pool = Executors.newFixedThreadPool(5);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            results.add(pool.submit(() -> {
                go.await();
                return mvc.perform(post("/api/v1/cart").with(auth(t)).contentType(MediaType.APPLICATION_JSON)
                        .content(add(p.getId(), 1, "Red", "M"))).andReturn().getResponse().getStatus();
            }));
        }
        go.countDown();
        for (Future<Integer> f : results) {
            assertEquals(200, f.get(30, TimeUnit.SECONDS));
        }
        pool.shutdown();
        mvc.perform(get("/api/v1/cart").with(auth(t)))
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].quantity").value(5));
    }

    @Test
    void differentSizeIsSeparateLine() throws Exception {
        Product p = product("s@x.com", "10.00");
        String t = register("a@x.com");
        mvc.perform(post("/api/v1/cart").with(auth(t)).contentType(MediaType.APPLICATION_JSON).content(add(p.getId(), 1, null, "M")));
        mvc.perform(post("/api/v1/cart").with(auth(t)).contentType(MediaType.APPLICATION_JSON).content(add(p.getId(), 1, null, "L")))
                .andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.items[0].size").value("M"))
                .andExpect(jsonPath("$.data.items[1].size").value("L"));
    }

    @Test
    void updateAndRemove() throws Exception {
        Product p = product("s@x.com", "10.00");
        String t = register("a@x.com");
        mvc.perform(post("/api/v1/cart").with(auth(t)).contentType(MediaType.APPLICATION_JSON).content(add(p.getId(), 1, null, null)));
        long id = json.readTree(mvc.perform(get("/api/v1/cart").with(auth(t))).andReturn().getResponse().getContentAsString())
                .get("data").get("items").get(0).get("id").asLong();
        mvc.perform(put("/api/v1/cart/" + id).with(auth(t)).contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].lineTotal").value(50.0))
                .andExpect(jsonPath("$.data.total").value(50.0));
        mvc.perform(delete("/api/v1/cart/" + id).with(auth(t)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(0))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(org.hamcrest.Matchers.containsString("\"total\":0.00")))
                .andExpect(jsonPath("$.data.count").value(0));
    }

    @Test
    void quantityZeroIs422() throws Exception {
        Product p = product("s@x.com", "10.00");
        String t = register("a@x.com");
        mvc.perform(post("/api/v1/cart").with(auth(t)).contentType(MediaType.APPLICATION_JSON).content(add(p.getId(), 1, null, null)));
        long id = json.readTree(mvc.perform(get("/api/v1/cart").with(auth(t))).andReturn().getResponse().getContentAsString())
                .get("data").get("items").get(0).get("id").asLong();
        mvc.perform(put("/api/v1/cart/" + id).with(auth(t)).contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":0}"))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(post("/api/v1/cart").with(auth(t)).contentType(MediaType.APPLICATION_JSON).content(add(p.getId(), 100, null, null)))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void cannotBuyOwnProduct() throws Exception {
        String t = register("s@x.com");
        Product p = data.product(users.findByEmailIgnoreCase("s@x.com").orElseThrow(), data.child(data.parent("P", 1), "C"), "Thing");
        mvc.perform(post("/api/v1/cart").with(auth(t)).contentType(MediaType.APPLICATION_JSON).content(add(p.getId(), 1, null, null)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.productId").exists());
    }

    @Test
    void unknownProductIs404() throws Exception {
        String t = register("a@x.com");
        mvc.perform(post("/api/v1/cart").with(auth(t)).contentType(MediaType.APPLICATION_JSON).content(add(99999, 1, null, null)))
                .andExpect(status().isNotFound());
    }

    @Test
    void cannotTouchOthersCartItem() throws Exception {
        Product p = product("s@x.com", "10.00");
        String t1 = register("a@x.com");
        String t2 = register("b@x.com");
        mvc.perform(post("/api/v1/cart").with(auth(t1)).contentType(MediaType.APPLICATION_JSON).content(add(p.getId(), 1, null, null)));
        long id = json.readTree(mvc.perform(get("/api/v1/cart").with(auth(t1))).andReturn().getResponse().getContentAsString())
                .get("data").get("items").get(0).get("id").asLong();
        mvc.perform(put("/api/v1/cart/" + id).with(auth(t2)).contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":2}"))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/cart/" + id).with(auth(t2))).andExpect(status().isNotFound());
    }

    @Test
    void unknownSizeIs422() throws Exception {
        Product p = product("s@x.com", "10.00");
        data.colorAndSize(p, "Red", "#f00", "S");
        data.colorAndSize(p, "Blue", "#00f", "M");
        String t = register("a@x.com");
        mvc.perform(post("/api/v1/cart").with(auth(t)).contentType(MediaType.APPLICATION_JSON).content(add(p.getId(), 1, "Red", "XL")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.size").exists());
        mvc.perform(post("/api/v1/cart").with(auth(t)).contentType(MediaType.APPLICATION_JSON).content(add(p.getId(), 1, "Green", "S")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.color").exists());
        mvc.perform(post("/api/v1/cart").with(auth(t)).contentType(MediaType.APPLICATION_JSON).content(add(p.getId(), 1, "Red", "S")))
                .andExpect(status().isOk());
    }

    @Test
    void requiresAuth() throws Exception {
        mvc.perform(get("/api/v1/cart")).andExpect(status().isUnauthorized());
    }

    @Test
    void overlongColorOrSizeIs422() throws Exception {
        Product p = product("s@x.com", "10.00");
        String t = register("a@x.com");
        mvc.perform(post("/api/v1/cart").with(auth(t)).contentType(MediaType.APPLICATION_JSON)
                        .content(add(p.getId(), 1, "c".repeat(65), null)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.color[0]").exists());
        mvc.perform(post("/api/v1/cart").with(auth(t)).contentType(MediaType.APPLICATION_JSON)
                        .content(add(p.getId(), 1, null, "s".repeat(65))))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.size[0]").exists());
    }
}
