package com.doubleclick.marktinhome.story;

import com.doubleclick.marktinhome.support.ApiTestBase;
import com.doubleclick.marktinhome.upload.Upload;
import com.doubleclick.marktinhome.upload.UploadRepository;
import com.doubleclick.marktinhome.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StoryIT extends ApiTestBase {

    @Autowired UserRepository users;
    @Autowired UploadRepository uploads;
    @Autowired JdbcTemplate jdbc;
    @Autowired StoryService service;
    private int seq;

    private long id(String email) {
        return users.findByEmailIgnoreCase(email).orElseThrow().getId();
    }

    private String uploaded(String email, String contentType) {
        String url = "/files/2026/12/" + (seq++) + "-" + email.hashCode() + "-" + contentType.replace('/', '-');
        uploads.save(new Upload(id(email), url, contentType, 67L));
        return url;
    }

    private ResultActions create(String token, String url) throws Exception {
        return mvc.perform(post("/api/v1/stories").with(auth(token)).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("imageUrl", url))));
    }

    private long postOk(String token, String email) throws Exception {
        String res = create(token, uploaded(email, "image/png")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(res).get("data").get("id").asLong();
    }

    private void befriend(String tokenA, long b) throws Exception {
        mvc.perform(post("/api/v1/conversations/" + b + "/messages").with(auth(tokenA))
                .contentType(MediaType.APPLICATION_JSON).content("{\"type\":\"TEXT\",\"body\":\"hi\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void partnersSeeStoriesStrangersDont() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        String c = register("c@x.com");
        postOk(a, "a@x.com");
        befriend(b, id("a@x.com"));

        mvc.perform(get("/api/v1/stories").with(auth(b)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].user.id").value(id("a@x.com")))
                .andExpect(jsonPath("$.data[0].mine").value(false))
                .andExpect(jsonPath("$.data[0].stories.length()").value(1));
        mvc.perform(get("/api/v1/stories").with(auth(c)))
                .andExpect(jsonPath("$.data.length()").value(0));
        mvc.perform(get("/api/v1/stories").with(auth(a)))
                .andExpect(jsonPath("$.data[0].mine").value(true));
    }

    @Test
    void orderingCallerFirstThenNewest() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        String c = register("c@x.com");
        befriend(a, id("b@x.com"));
        befriend(a, id("c@x.com"));
        postOk(b, "b@x.com");
        postOk(c, "c@x.com");
        postOk(a, "a@x.com");

        mvc.perform(get("/api/v1/stories").with(auth(a)))
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[0].mine").value(true))
                .andExpect(jsonPath("$.data[1].user.id").value(id("c@x.com")))
                .andExpect(jsonPath("$.data[2].user.id").value(id("b@x.com")));
    }

    @Test
    void expiredStoryHidden() throws Exception {
        String a = register("a@x.com");
        long sid = postOk(a, "a@x.com");
        jdbc.update("update stories set expires_at = utc_timestamp(6) - interval 1 minute where id = ?", sid);

        mvc.perform(get("/api/v1/stories").with(auth(a)))
                .andExpect(jsonPath("$.data.length()").value(0));
        assertEquals(1, jdbc.queryForObject("select count(*) from stories", Integer.class));
    }

    @Test
    void storyNeedsOwnImageUpload() throws Exception {
        String a = register("a@x.com");
        register("b@x.com");
        String theirs = uploaded("b@x.com", "image/png");
        String pdf = uploaded("a@x.com", "application/pdf");

        create(a, theirs).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.imageUrl[0]").value("Upload the image first."));
        create(a, pdf).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.imageUrl[0]").value("Upload the image first."));
        assertEquals(0, jdbc.queryForObject("select count(*) from stories", Integer.class));
    }

    @Test
    void createdStoryExpiresInADay() throws Exception {
        String a = register("a@x.com");
        postOk(a, "a@x.com");
        assertEquals(24L * 3600, jdbc.queryForObject(
                "select timestampdiff(second, created_at, expires_at) from stories", Long.class));
    }

    @Test
    void deleteOwnOnly() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long sid = postOk(a, "a@x.com");

        mvc.perform(delete("/api/v1/stories/" + sid).with(auth(b)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Story not found."));
        mvc.perform(delete("/api/v1/stories/" + sid).with(auth(a)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(org.hamcrest.Matchers.nullValue()));
        assertEquals(0, jdbc.queryForObject("select count(*) from stories", Integer.class));
    }

    @Test
    void cleanupDeletesExpired() throws Exception {
        String a = register("a@x.com");
        long old = postOk(a, "a@x.com");
        long live = postOk(a, "a@x.com");
        jdbc.update("update stories set expires_at = utc_timestamp(6) - interval 1 minute where id = ?", old);

        new StoryCleanup(service).run();

        assertEquals(1, jdbc.queryForObject("select count(*) from stories", Integer.class));
        assertEquals(live, jdbc.queryForObject("select id from stories", Long.class));
    }
}
