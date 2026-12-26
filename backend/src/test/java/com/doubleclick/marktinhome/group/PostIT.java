package com.doubleclick.marktinhome.group;

import com.doubleclick.marktinhome.support.ApiTestBase;
import com.doubleclick.marktinhome.upload.Upload;
import com.doubleclick.marktinhome.upload.UploadRepository;
import com.doubleclick.marktinhome.user.UserRepository;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PostIT extends ApiTestBase {

    @Autowired UserRepository users;
    @Autowired UploadRepository uploads;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManagerFactory emf;
    @Autowired @Qualifier("pushExecutor") ThreadPoolTaskExecutor pushExecutor;
    @Autowired @Qualifier("socketExecutor") ThreadPoolTaskExecutor socketExecutor;
    private int seq;

    private long id(String email) {
        return users.findByEmailIgnoreCase(email).orElseThrow().getId();
    }

    private String uploaded(String email, String contentType) {
        String url = "/files/2026/12/p" + (seq++) + "-" + email.hashCode() + "-" + contentType.replace('/', '-');
        uploads.save(new Upload(id(email), url, contentType, 67L));
        return url;
    }

    private Map<String, String> item(String url, String type) {
        return Map.of("url", url, "type", type);
    }

    private Map<String, Object> req(String body, List<Map<String, String>> media) {
        Map<String, Object> m = new HashMap<>();
        m.put("body", body);
        m.put("media", media);
        return m;
    }

    private long group(String token) throws Exception {
        String res = mvc.perform(post("/api/v1/groups").with(auth(token)).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("name", "G", "details", "d")))).andReturn()
                .getResponse().getContentAsString();
        return json.readTree(res).get("data").get("id").asLong();
    }

    private ResultActions createPost(String token, long gid, Map<String, Object> body) throws Exception {
        return mvc.perform(post("/api/v1/groups/" + gid + "/posts").with(auth(token))
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
    }

    private ResultActions editPost(String token, long pid, Map<String, Object> body) throws Exception {
        return mvc.perform(put("/api/v1/posts/" + pid).with(auth(token))
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
    }

    private long postOk(String token, long gid, String body) throws Exception {
        String res = createPost(token, gid, req(body, List.of())).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(res).get("data").get("id").asLong();
    }

    private ResultActions react(String token, long pid, String reaction) throws Exception {
        return mvc.perform(put("/api/v1/posts/" + pid + "/reaction").with(auth(token))
                .contentType(MediaType.APPLICATION_JSON).content("{\"reaction\":\"" + reaction + "\"}"));
    }

    @Test
    void textOnlyPost() throws Exception {
        String a = register("a@x.com");
        long gid = group(a);
        createPost(a, gid, req("Hello", null)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.body").value("Hello"))
                .andExpect(jsonPath("$.data.groupId").value(gid))
                .andExpect(jsonPath("$.data.author.id").value(id("a@x.com")))
                .andExpect(jsonPath("$.data.media.length()").value(0))
                .andExpect(jsonPath("$.data.edited").value(false))
                .andExpect(jsonPath("$.data.reactionCount").value(0))
                .andExpect(jsonPath("$.data.myReaction").value(nullValue()))
                .andExpect(jsonPath("$.data.commentCount").value(0))
                .andExpect(jsonPath("$.data.canEdit").value(true))
                .andExpect(jsonPath("$.data.canDelete").value(true));
    }

    @Test
    void imagesPostKeepsOrder() throws Exception {
        String a = register("a@x.com");
        long gid = group(a);
        String u1 = uploaded("a@x.com", "image/png");
        String u2 = uploaded("a@x.com", "image/jpeg");
        String u3 = uploaded("a@x.com", "image/png");
        String res = createPost(a, gid, req(null, List.of(item(u3, "IMAGE"), item(u1, "IMAGE"), item(u2, "IMAGE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.media[0].url").value(u3))
                .andExpect(jsonPath("$.data.media[1].url").value(u1))
                .andExpect(jsonPath("$.data.media[2].url").value(u2))
                .andExpect(jsonPath("$.data.media[0].type").value("IMAGE"))
                .andExpect(jsonPath("$.data.media[2].type").value("IMAGE"))
                .andReturn().getResponse().getContentAsString();
        long pid = json.readTree(res).get("data").get("id").asLong();
        mvc.perform(get("/api/v1/posts/" + pid).with(auth(a)))
                .andExpect(jsonPath("$.data.media[0].url").value(u3))
                .andExpect(jsonPath("$.data.media[1].url").value(u1))
                .andExpect(jsonPath("$.data.shareUrl").value("marktinhome://group/" + gid + "/post/" + pid));
    }

    @Test
    void videoPostTakesExactlyOne() throws Exception {
        String a = register("a@x.com");
        long gid = group(a);
        String v1 = uploaded("a@x.com", "video/mp4");
        String v2 = uploaded("a@x.com", "video/mp4");
        String img = uploaded("a@x.com", "image/png");
        createPost(a, gid, req(null, List.of(item(v1, "VIDEO")))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.media[0].type").value("VIDEO"));
        createPost(a, gid, req(null, List.of(item(v1, "VIDEO"), item(img, "IMAGE"))))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.data.errors.media").exists());
        createPost(a, gid, req(null, List.of(item(v1, "VIDEO"), item(v2, "VIDEO"))))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.data.errors.media").exists());
        List<Map<String, String>> eleven = new ArrayList<>();
        for (int i = 0; i < 11; i++) eleven.add(item(uploaded("a@x.com", "image/png"), "IMAGE"));
        createPost(a, gid, req(null, eleven)).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.media[0]").value("Add 1 to 10 photos, or a single video."));
    }

    @Test
    void emptyPostIs422() throws Exception {
        String a = register("a@x.com");
        long gid = group(a);
        createPost(a, gid, req(null, null)).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.body[0]").value("Write something or add a photo or video."));
        createPost(a, gid, req("   ", List.of())).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.body[0]").value("Write something or add a photo or video."));
    }

    @Test
    void foreignOrWrongTypeMediaIs422() throws Exception {
        String a = register("a@x.com");
        register("b@x.com");
        long gid = group(a);
        String theirs = uploaded("b@x.com", "image/png");
        String pdf = uploaded("a@x.com", "application/pdf");
        String webm = uploaded("a@x.com", "video/webm");
        createPost(a, gid, req("x", List.of(item(theirs, "IMAGE")))).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.media[0]").value("Upload the file first."));
        createPost(a, gid, req("x", List.of(item(pdf, "IMAGE")))).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.media[0]").value("Upload the file first."));
        createPost(a, gid, req("x", List.of(item(webm, "VIDEO")))).andExpect(status().isUnprocessableContent());
        createPost(a, gid, req("x", List.of(item("https://elsewhere.example/a.jpg", "IMAGE"))))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void feedIsNewestFirstAndPaged() throws Exception {
        String a = register("a@x.com");
        long gid = group(a);
        long last = 0;
        for (int i = 1; i <= 25; i++) last = postOk(a, gid, "p" + i);
        mvc.perform(get("/api/v1/groups/" + gid + "/posts?perPage=10&page=3").with(auth(a)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(5))
                .andExpect(jsonPath("$.data[0].body").value("p5"))
                .andExpect(jsonPath("$.data[4].body").value("p1"))
                .andExpect(jsonPath("$.meta.total").value(25));
        mvc.perform(get("/api/v1/groups/" + gid + "/posts?perPage=10").with(auth(a)))
                .andExpect(jsonPath("$.data.length()").value(10))
                .andExpect(jsonPath("$.data[0].id").value(last))
                .andExpect(jsonPath("$.data[0].body").value("p25"));
    }

    @Test
    void onlyAuthorEditsPost() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long gid = group(a);
        String keep = uploaded("b@x.com", "image/png");
        String drop = uploaded("b@x.com", "image/png");
        String res = createPost(b, gid, req("first", List.of(item(keep, "IMAGE"), item(drop, "IMAGE"))))
                .andReturn().getResponse().getContentAsString();
        long pid = json.readTree(res).get("data").get("id").asLong();

        editPost(a, pid, req("hijack", List.of())).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Only the author can change this post."));
        assertEquals("first", jdbc.queryForObject("select body from posts where id = ?", String.class, pid));

        jdbc.update("update post_media set url = '/files/legacy-held.jpg' where post_id = ? and url = ?", pid, drop);
        editPost(b, pid, req("second", List.of(item(keep, "IMAGE"), item("/files/legacy-held.jpg", "IMAGE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.edited").value(true))
                .andExpect(jsonPath("$.data.body").value("second"))
                .andExpect(jsonPath("$.data.media.length()").value(2))
                .andExpect(jsonPath("$.data.media[1].url").value("/files/legacy-held.jpg"));
        editPost(b, pid, req("third", List.of(item(keep, "IMAGE")))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.media.length()").value(1));
        // a URL that was dropped is no longer held, so it is not accepted again
        editPost(b, pid, req("fourth", List.of(item("/files/legacy-held.jpg", "IMAGE"))))
                .andExpect(status().isUnprocessableContent());
        editPost(b, pid, req(null, List.of())).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.body").exists());
    }

    @Test
    void authorOrGroupOwnerDeletesPost() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        String c = register("c@x.com");
        long gid = group(a);
        long pid = postOk(b, gid, "mine");
        mvc.perform(delete("/api/v1/posts/" + pid).with(auth(c))).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You can't delete this post."));
        mvc.perform(get("/api/v1/posts/" + pid).with(auth(a))).andExpect(jsonPath("$.data.canDelete").value(true))
                .andExpect(jsonPath("$.data.canEdit").value(false));
        mvc.perform(get("/api/v1/posts/" + pid).with(auth(c))).andExpect(jsonPath("$.data.canDelete").value(false));
        mvc.perform(delete("/api/v1/posts/" + pid).with(auth(a))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(nullValue()));
        mvc.perform(get("/api/v1/posts/" + pid).with(auth(a))).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Post not found."));
        long own = postOk(b, gid, "again");
        mvc.perform(delete("/api/v1/posts/" + own).with(auth(b))).andExpect(status().isOk());
    }

    @Test
    void reactionUpsertsAndCounts() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long pid = postOk(a, group(a), "hi");
        react(a, pid, "LIKE").andExpect(status().isOk()).andExpect(jsonPath("$.data.reactionCount").value(1))
                .andExpect(jsonPath("$.data.myReaction").value("LIKE"));
        react(b, pid, "LOVE").andExpect(jsonPath("$.data.reactionCount").value(2));
        react(a, pid, "WOW").andExpect(status().isOk()).andExpect(jsonPath("$.data.reactionCount").value(2))
                .andExpect(jsonPath("$.data.myReaction").value("WOW"));
        mvc.perform(get("/api/v1/posts/" + pid).with(auth(a))).andExpect(jsonPath("$.data.myReaction").value("WOW"))
                .andExpect(jsonPath("$.data.reactionCount").value(2));
        mvc.perform(delete("/api/v1/posts/" + pid + "/reaction").with(auth(a))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reactionCount").value(1))
                .andExpect(jsonPath("$.data.myReaction").value(nullValue()));
        mvc.perform(delete("/api/v1/posts/" + pid + "/reaction").with(auth(a))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reactionCount").value(1));
        react(a, 9999, "LIKE").andExpect(status().isNotFound());
    }

    @Test
    void concurrentReactionsKeepOneRow() throws Exception {
        String a = register("a@x.com");
        long pid = postOk(a, group(a), "hi");
        String[] kinds = {"LIKE", "LOVE", "HAHA", "WOW", "SAD", "ANGRY", "LIKE", "WOW"};
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<MvcResult>> results = new ArrayList<>();
        for (String kind : kinds) {
            results.add(pool.submit(() -> {
                go.await();
                return react(a, pid, kind).andReturn();
            }));
        }
        go.countDown();
        List<Integer> codes = new ArrayList<>();
        for (Future<MvcResult> f : results) codes.add(f.get(30, TimeUnit.SECONDS).getResponse().getStatus());
        pool.shutdown();
        assertEquals(List.of(200, 200, 200, 200, 200, 200, 200, 200), codes);
        assertEquals(1, jdbc.queryForObject("select count(*) from post_reactions where post_id = ? and user_id = ?",
                Integer.class, pid, id("a@x.com")));
    }

    @Test
    void unknownReactionIs422() throws Exception {
        String a = register("a@x.com");
        long pid = postOk(a, group(a), "hi");
        react(a, pid, "SMILE").andExpect(status().isUnprocessableContent());
        mvc.perform(put("/api/v1/posts/" + pid + "/reaction").with(auth(a)).contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andExpect(status().isUnprocessableContent());
    }

    @Test
    void deletingPostRemovesEverythingUnderIt() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long gid = group(a);
        String i1 = uploaded("b@x.com", "image/png");
        String i2 = uploaded("b@x.com", "image/png");
        String res = createPost(b, gid, req("x", List.of(item(i1, "IMAGE"), item(i2, "IMAGE"))))
                .andReturn().getResponse().getContentAsString();
        long pid = json.readTree(res).get("data").get("id").asLong();
        react(a, pid, "LIKE");
        react(b, pid, "LOVE");
        long c1 = jdbc.queryForObject("insert into post_comments (post_id, user_id, body) values (?, ?, 'c') returning id",
                Long.class, pid, id("a@x.com"));
        jdbc.queryForObject("insert into post_comments (post_id, user_id, parent_comment_id, body) values (?, ?, ?, 'r') returning id",
                Long.class, pid, id("b@x.com"), c1);
        jdbc.update("insert into comment_likes (comment_id, user_id) values (?, ?)", c1, id("b@x.com"));
        mvc.perform(get("/api/v1/posts/" + pid).with(auth(a))).andExpect(jsonPath("$.data.commentCount").value(2));
        mvc.perform(get("/api/v1/groups/" + gid).with(auth(a))).andExpect(jsonPath("$.data.postCount").value(1));

        mvc.perform(delete("/api/v1/posts/" + pid).with(auth(b))).andExpect(status().isOk());
        for (String t : List.of("post_media", "post_reactions", "post_comments")) {
            assertEquals(0, jdbc.queryForObject("select count(*) from " + t + " where post_id = ?", Integer.class, pid), t);
        }
        assertEquals(0, jdbc.queryForObject("select count(*) from comment_likes", Integer.class));
        mvc.perform(get("/api/v1/groups/" + gid).with(auth(a))).andExpect(jsonPath("$.data.postCount").value(0));
    }

    @Test
    void feedQueryCountDoesNotGrow() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long gid = group(a);
        for (int i = 0; i < 2; i++) seedRichPost(a, b, gid, i);
        statements(a, gid); // the token's first use also slides its expiry; measure after that
        long small = statements(a, gid);
        for (int i = 2; i < 8; i++) seedRichPost(a, b, gid, i);
        assertEquals(small, statements(a, gid));
        mvc.perform(get("/api/v1/groups/" + gid + "/posts").with(auth(a)))
                .andExpect(jsonPath("$.data.length()").value(8))
                .andExpect(jsonPath("$.data[0].reactionCount").value(2))
                .andExpect(jsonPath("$.data[0].commentCount").value(1))
                .andExpect(jsonPath("$.data[0].media.length()").value(1));
    }

    @Test
    void concurrentEditsKeepOneMediaList() throws Exception {
        String a = register("a@x.com");
        long gid = group(a);
        String first = uploaded("a@x.com", "image/png");
        long pid = json.readTree(createPost(a, gid, req("x", List.of(item(first, "IMAGE"))))
                .andReturn().getResponse().getContentAsString()).get("data").get("id").asLong();
        List<List<Map<String, String>>> lists = new ArrayList<>();
        for (int k = 0; k < 6; k++) {
            List<Map<String, String>> l = new ArrayList<>();
            for (int i = 0; i < 8; i++) l.add(item(uploaded("a@x.com", "image/png"), "IMAGE"));
            lists.add(l);
        }
        ExecutorService pool = Executors.newFixedThreadPool(6);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<MvcResult>> results = new ArrayList<>();
        for (List<Map<String, String>> l : lists) {
            results.add(pool.submit(() -> {
                go.await();
                return editPost(a, pid, req("y", l)).andReturn();
            }));
        }
        go.countDown();
        for (Future<MvcResult> f : results) assertEquals(200, f.get(30, TimeUnit.SECONDS).getResponse().getStatus());
        pool.shutdown();
        List<String> urls = jdbc.queryForList("select url from post_media where post_id = ? order by position", String.class, pid);
        assertEquals(8, urls.size());
        assertEquals(true, lists.stream().anyMatch(l -> l.stream().map(m -> m.get("url")).toList().equals(urls)));
    }

    @Test
    void editRacingDeleteNeverAnswers500() throws Exception {
        String a = register("a@x.com");
        long gid = group(a);
        for (int round = 0; round < 5; round++) {
            String img = uploaded("a@x.com", "image/png");
            long pid = postOk(a, gid, "x");
            ExecutorService pool = Executors.newFixedThreadPool(2);
            CountDownLatch go = new CountDownLatch(1);
            Future<MvcResult> e = pool.submit(() -> {
                go.await();
                return editPost(a, pid, req("y", List.of(item(img, "IMAGE")))).andReturn();
            });
            Future<MvcResult> d = pool.submit(() -> {
                go.await();
                return mvc.perform(delete("/api/v1/posts/" + pid).with(auth(a))).andReturn();
            });
            go.countDown();
            int ec = e.get(30, TimeUnit.SECONDS).getResponse().getStatus();
            int dc = d.get(30, TimeUnit.SECONDS).getResponse().getStatus();
            pool.shutdown();
            assertEquals(true, ec == 200 || ec == 404, "edit " + ec);
            assertEquals(true, dc == 200 || dc == 404, "delete " + dc);
        }
    }

    @Test
    void heldUrlWithWrongTypeIs422() throws Exception {
        String a = register("a@x.com");
        long gid = group(a);
        String img = uploaded("a@x.com", "image/png");
        long pid = json.readTree(createPost(a, gid, req("x", List.of(item(img, "IMAGE"))))
                .andReturn().getResponse().getContentAsString()).get("data").get("id").asLong();
        editPost(a, pid, req("x", List.of(item(img, "VIDEO")))).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.media").exists());
    }

    @Test
    void sameCreatedAtOrdersByIdDescending() throws Exception {
        String a = register("a@x.com");
        long gid = group(a);
        long p1 = postOk(a, gid, "one");
        long p2 = postOk(a, gid, "two");
        jdbc.update("update posts set created_at = '2026-01-01T00:00:00Z' where group_id = ?", gid);
        mvc.perform(get("/api/v1/groups/" + gid + "/posts").with(auth(a)))
                .andExpect(jsonPath("$.data[0].id").value(p2)).andExpect(jsonPath("$.data[1].id").value(p1));
    }

    @Test
    void existingMeansThisPostOnly() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long gid = group(a);
        jdbc.update("insert into posts (group_id, author_id, body) values (?, ?, 'other')", gid, id("a@x.com"));
        long other = jdbc.queryForObject("select max(id) from posts", Long.class);
        jdbc.update("insert into post_media (post_id, url, type, position) values (?, 'https://legacy.example/x.jpg', 'IMAGE', 0)", other);
        long mine = postOk(a, gid, "mine");
        editPost(a, mine, req("mine", List.of(item("https://legacy.example/x.jpg", "IMAGE"))))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.data.errors.media").exists());
    }

    @Test
    void nonAuthorWithForeignMediaGets403() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long pid = postOk(a, group(a), "x");
        editPost(b, pid, req("x", List.of(item(uploaded("a@x.com", "image/png"), "IMAGE"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void bodyOver5000Is422() throws Exception {
        String a = register("a@x.com");
        long gid = group(a);
        createPost(a, gid, req("x".repeat(5001), List.of())).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.body[0]").value("A post can be up to 5000 characters."));
        createPost(a, gid, req("x".repeat(5000), List.of())).andExpect(status().isOk());
    }

    @Test
    void postingToMissingGroupIs404() throws Exception {
        String a = register("a@x.com");
        createPost(a, 9999, req("x", List.of())).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Group not found."));
    }

    @Test
    void editChangesUpdatedAtAndKeepsCreatedAt() throws Exception {
        String a = register("a@x.com");
        long pid = postOk(a, group(a), "x");
        jdbc.update("update posts set created_at = created_at - interval '1 minute', "
                + "updated_at = updated_at - interval '1 minute' where id = ?", pid);
        String before = json.readTree(mvc.perform(get("/api/v1/posts/" + pid).with(auth(a))).andReturn()
                .getResponse().getContentAsString()).get("data").toString();
        editPost(a, pid, req("y", List.of())).andExpect(status().isOk());
        String after = json.readTree(mvc.perform(get("/api/v1/posts/" + pid).with(auth(a))).andReturn()
                .getResponse().getContentAsString()).get("data").toString();
        var b = json.readTree(before);
        var c = json.readTree(after);
        assertEquals(b.get("createdAt").asString(), c.get("createdAt").asString());
        assertEquals(true, c.get("updatedAt").asString().compareTo(b.get("updatedAt").asString()) > 0);
        assertEquals(true, c.get("edited").asBoolean());
    }

    @Test
    void unknownMediaTypeIs422OnMedia() throws Exception {
        String a = register("a@x.com");
        long gid = group(a);
        createPost(a, gid, req("x", List.of(item(uploaded("a@x.com", "image/png"), "GIF"))))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.media").exists());
    }

    private void seedRichPost(String a, String b, long gid, int i) throws Exception {
        String img = uploaded("b@x.com", "image/png");
        String res = createPost(b, gid, req("p" + i, List.of(item(img, "IMAGE")))).andReturn().getResponse().getContentAsString();
        long pid = json.readTree(res).get("data").get("id").asLong();
        react(a, pid, "LIKE");
        react(b, pid, "LOVE");
        jdbc.update("insert into post_comments (post_id, user_id, body) values (?, ?, 'c')", pid, id("a@x.com"));
    }

    private long statements(String token, long gid) throws Exception {
        for (ThreadPoolTaskExecutor ex : List.of(pushExecutor, socketExecutor)) {
            var pool = ex.getThreadPoolExecutor();
            await().atMost(java.time.Duration.ofSeconds(5)).until(() -> pool.getCompletedTaskCount() == pool.getTaskCount());
        }
        Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();
        boolean was = stats.isStatisticsEnabled();
        stats.setStatisticsEnabled(true);
        try {
            stats.clear();
            mvc.perform(get("/api/v1/groups/" + gid + "/posts").with(auth(token))).andExpect(status().isOk());
            return stats.getPrepareStatementCount();
        } finally {
            stats.setStatisticsEnabled(was);
        }
    }
}
