package com.doubleclick.marktinhome.catalog;

import com.doubleclick.marktinhome.support.ApiTestBase;
import com.doubleclick.marktinhome.support.TestData;
import com.doubleclick.marktinhome.user.User;
import com.doubleclick.marktinhome.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EngagementIT extends ApiTestBase {

    @Autowired TestData data;
    @Autowired UserRepository users;

    private Product product(User seller) {
        return data.product(seller, data.child(data.parent("P", 1), "C"), "Thing");
    }

    private void rate(String token, long productId, int stars) throws Exception {
        mvc.perform(post("/api/v1/products/" + productId + "/rating").with(auth(token))
                .contentType(MediaType.APPLICATION_JSON).content("{\"stars\":" + stars + "}"));
    }

    @Test
    void favoriteIsIdempotentAndListed() throws Exception {
        Product p = product(data.user("s@x.com"));
        String t = register("a@x.com");
        mvc.perform(post("/api/v1/favorites/" + p.getId()).with(auth(t))).andExpect(status().isOk());
        mvc.perform(post("/api/v1/favorites/" + p.getId()).with(auth(t))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isEmpty());
        mvc.perform(get("/api/v1/favorites").with(auth(t)))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(p.getId()));
        mvc.perform(get("/api/v1/products/" + p.getId()).with(auth(t)))
                .andExpect(jsonPath("$.data.isFavorite").value(true));
        mvc.perform(delete("/api/v1/favorites/" + p.getId()).with(auth(t))).andExpect(status().isOk());
        mvc.perform(delete("/api/v1/favorites/" + p.getId()).with(auth(t))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/products/" + p.getId()).with(auth(t)))
                .andExpect(jsonPath("$.data.isFavorite").value(false));
        mvc.perform(post("/api/v1/favorites/99999").with(auth(t))).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/favorites")).andExpect(status().isUnauthorized());
    }

    @Test
    void ratingAveragesAndUpserts() throws Exception {
        Product p = product(data.user("s@x.com"));
        String t1 = register("a@x.com");
        String t2 = register("b@x.com");
        mvc.perform(post("/api/v1/products/" + p.getId() + "/rating").with(auth(t1))
                .contentType(MediaType.APPLICATION_JSON).content("{\"stars\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.myRating").value(5));
        mvc.perform(post("/api/v1/products/" + p.getId() + "/rating").with(auth(t2))
                .contentType(MediaType.APPLICATION_JSON).content("{\"stars\":4}"))
                .andExpect(jsonPath("$.data.avgRating").value(4.50))
                .andExpect(jsonPath("$.data.ratingCount").value(2));
        mvc.perform(post("/api/v1/products/" + p.getId() + "/rating").with(auth(t1))
                .contentType(MediaType.APPLICATION_JSON).content("{\"stars\":3}"))
                .andExpect(jsonPath("$.data.avgRating").value(3.50))
                .andExpect(jsonPath("$.data.ratingCount").value(2));
        mvc.perform(get("/api/v1/products/" + p.getId()).with(auth(t1)))
                .andExpect(jsonPath("$.data.myRating").value(3))
                .andExpect(jsonPath("$.data.avgRating").value(3.50));
    }

    @Test
    void sellerCannotRateOwnProduct() throws Exception {
        String t = register("seller@x.com");
        User seller = users.findByEmailIgnoreCase("seller@x.com").orElseThrow();
        Product p = product(seller);
        mvc.perform(post("/api/v1/products/" + p.getId() + "/rating").with(auth(t))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"stars\":5}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You can't rate your own product."));
    }

    @Test
    void ratingOutOfRangeIs422() throws Exception {
        Product p = product(data.user("s@x.com"));
        String t = register("a@x.com");
        mvc.perform(post("/api/v1/products/" + p.getId() + "/rating").with(auth(t))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"stars\":0}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.stars").exists());
    }

    @Test
    void concurrentRatingsKeepAggregatesConsistent() throws Exception {
        Product p = product(data.user("s@x.com"));
        java.util.List<String> tokens = new java.util.ArrayList<>();
        for (int i = 0; i < 8; i++) tokens.add(register("u" + i + "@x.com"));
        var pool = java.util.concurrent.Executors.newFixedThreadPool(8);
        var futures = new java.util.ArrayList<java.util.concurrent.Future<?>>();
        for (int i = 0; i < 8; i++) {
            String t = tokens.get(i);
            int stars = i % 5 + 1;
            futures.add(pool.submit(() -> { rate(t, p.getId(), stars); return null; }));
        }
        for (var f : futures) f.get();
        pool.shutdown();
        // stars: 1,2,3,4,5,1,2,3 = 21 / 8 = 2.625 -> 2.63
        mvc.perform(get("/api/v1/products/" + p.getId()))
                .andExpect(jsonPath("$.data.ratingCount").value(8))
                .andExpect(jsonPath("$.data.avgRating").value(2.63));
    }

    @Test
    void commentsNewestFirstWithAuthor() throws Exception {
        Product p = product(data.user("s@x.com"));
        String t = register("a@x.com");
        for (String body : new String[]{"first", "second"}) {
            mvc.perform(post("/api/v1/products/" + p.getId() + "/comments").with(auth(t))
                    .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"" + body + "\"}"))
                    .andExpect(status().isOk());
        }
        mvc.perform(get("/api/v1/products/" + p.getId() + "/comments"))
                .andExpect(jsonPath("$.data[0].body").value("second"))
                .andExpect(jsonPath("$.data[0].user.name").value("Test User"))
                .andExpect(jsonPath("$.meta.total").value(2));
        mvc.perform(post("/api/v1/products/" + p.getId() + "/comments").with(auth(t))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"  \"}"))
                .andExpect(status().isUnprocessableContent());
    }
}
