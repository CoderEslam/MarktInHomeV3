package com.doubleclick.marktinhome.group;

import com.doubleclick.marktinhome.support.ApiTestBase;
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
import org.springframework.test.web.servlet.ResultActions;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PostCommentIT extends ApiTestBase {

    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManagerFactory emf;
    @Autowired TransactionTemplate tx;
    @Autowired @Qualifier("pushExecutor") ThreadPoolTaskExecutor pushExecutor;
    @Autowired @Qualifier("socketExecutor") ThreadPoolTaskExecutor socketExecutor;

    @SuppressWarnings("unchecked")
    private final Future<MvcResult>[] replyHolder = new Future[1];

    private long id(String email) {
        return users.findByEmailIgnoreCase(email).orElseThrow().getId();
    }

    private long group(String token) throws Exception {
        String res = mvc.perform(post("/api/v1/groups").with(auth(token)).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("name", "G", "details", "d")))).andReturn()
                .getResponse().getContentAsString();
        return json.readTree(res).get("data").get("id").asLong();
    }

    private long postIn(String token, long gid) throws Exception {
        String res = mvc.perform(post("/api/v1/groups/" + gid + "/posts").with(auth(token))
                .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"hi\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readTree(res).get("data").get("id").asLong();
    }

    private ResultActions comment(String token, long pid, String body, Long parent) throws Exception {
        Map<String, Object> m = new HashMap<>();
        m.put("body", body);
        m.put("parentCommentId", parent);
        return mvc.perform(post("/api/v1/posts/" + pid + "/comments").with(auth(token))
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(m)));
    }

    private long commentOk(String token, long pid, String body, Long parent) throws Exception {
        String res = comment(token, pid, body, parent).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(res).get("data").get("id").asLong();
    }

    private ResultActions like(String token, long cid) throws Exception {
        return mvc.perform(put("/api/v1/comments/" + cid + "/like").with(auth(token)));
    }

    private ResultActions unlike(String token, long cid) throws Exception {
        return mvc.perform(delete("/api/v1/comments/" + cid + "/like").with(auth(token)));
    }

    private int commentCount(String token, long pid) throws Exception {
        String res = mvc.perform(get("/api/v1/posts/" + pid).with(auth(token))).andReturn().getResponse().getContentAsString();
        return json.readTree(res).get("data").get("commentCount").asInt();
    }

    @Test
    void commentsOldestFirstWithCounts() throws Exception {
        String a = register("a@x.com");
        long pid = postIn(a, group(a));
        long c1 = commentOk(a, pid, "first", null);
        commentOk(a, pid, "second", null);
        commentOk(a, pid, "r1", c1);
        commentOk(a, pid, "r2", c1);
        like(a, c1).andExpect(status().isOk());
        mvc.perform(get("/api/v1/posts/" + pid + "/comments").with(auth(a)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].id").value(c1))
                .andExpect(jsonPath("$.data[0].postId").value(pid))
                .andExpect(jsonPath("$.data[0].body").value("first"))
                .andExpect(jsonPath("$.data[0].user.id").value(id("a@x.com")))
                .andExpect(jsonPath("$.data[0].replyCount").value(2))
                .andExpect(jsonPath("$.data[0].likeCount").value(1))
                .andExpect(jsonPath("$.data[0].likedByMe").value(true))
                .andExpect(jsonPath("$.data[0].canDelete").value(true))
                .andExpect(jsonPath("$.data[1].replyCount").value(0))
                .andExpect(jsonPath("$.data[1].likeCount").value(0))
                .andExpect(jsonPath("$.data[1].likedByMe").value(false))
                .andExpect(jsonPath("$.meta.total").value(2));
    }

    @Test
    void repliesListedOldestFirst() throws Exception {
        String a = register("a@x.com");
        long pid = postIn(a, group(a));
        long c1 = commentOk(a, pid, "first", null);
        long r1 = commentOk(a, pid, "r1", c1);
        long r2 = commentOk(a, pid, "r2", c1);
        mvc.perform(get("/api/v1/comments/" + c1 + "/replies").with(auth(a)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].id").value(r1))
                .andExpect(jsonPath("$.data[1].id").value(r2))
                .andExpect(jsonPath("$.data[0].parentCommentId").value(c1))
                .andExpect(jsonPath("$.data[0].replyCount").value(0));
        mvc.perform(get("/api/v1/comments/" + r1 + "/replies").with(auth(a)))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("Comment not found."));
        mvc.perform(get("/api/v1/comments/999999/replies").with(auth(a))).andExpect(status().isNotFound());
    }

    @Test
    void replyOnlyToTopLevelCommentOfSamePost() throws Exception {
        String a = register("a@x.com");
        long gid = group(a);
        long p1 = postIn(a, gid);
        long p2 = postIn(a, gid);
        long top = commentOk(a, p1, "top", null);
        long reply = commentOk(a, p1, "reply", top);
        long other = commentOk(a, p2, "other", null);
        String msg = "You can only reply to a comment on this post.";
        comment(a, p1, "x", reply).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.parentCommentId[0]").value(msg));
        comment(a, p1, "x", other).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.parentCommentId[0]").value(msg));
        comment(a, p1, "x", 999999L).andExpect(status().isUnprocessableContent());
        comment(a, p1, "fine", top).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.parentCommentId").value(top))
                .andExpect(jsonPath("$.data.replyCount").value(0));
    }

    @Test
    void commentDeleteRights() throws Exception {
        String owner = register("owner@x.com");
        String author = register("author@x.com"); // the post's author
        String writer = register("writer@x.com"); // comment author
        String stranger = register("stranger@x.com");
        long gid = group(owner);
        long pid = postIn(author, gid);
        long c1 = commentOk(writer, pid, "c1", null);
        mvc.perform(delete("/api/v1/comments/" + c1).with(auth(stranger))).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You can't delete this comment."));
        mvc.perform(get("/api/v1/posts/" + pid + "/comments").with(auth(stranger)))
                .andExpect(jsonPath("$.data[0].canDelete").value(false));
        mvc.perform(get("/api/v1/posts/" + pid + "/comments").with(auth(author)))
                .andExpect(jsonPath("$.data[0].canDelete").value(true));
        mvc.perform(get("/api/v1/posts/" + pid + "/comments").with(auth(owner)))
                .andExpect(jsonPath("$.data[0].canDelete").value(true));
        mvc.perform(delete("/api/v1/comments/" + c1).with(auth(writer))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(org.hamcrest.Matchers.nullValue()));
        long c2 = commentOk(writer, pid, "c2", null);
        mvc.perform(delete("/api/v1/comments/" + c2).with(auth(author))).andExpect(status().isOk());
        long c3 = commentOk(writer, pid, "c3", null);
        mvc.perform(delete("/api/v1/comments/" + c3).with(auth(owner))).andExpect(status().isOk());
        mvc.perform(delete("/api/v1/comments/" + c3).with(auth(owner))).andExpect(status().isNotFound());
    }

    @Test
    void sameTimestampCommentsAndRepliesOrderById() throws Exception {
        String a = register("a@x.com");
        long pid = postIn(a, group(a));
        long c1 = commentOk(a, pid, "c1", null);
        long c2 = commentOk(a, pid, "c2", null);
        long c3 = commentOk(a, pid, "c3", null);
        long r1 = commentOk(a, pid, "r1", c1);
        long r2 = commentOk(a, pid, "r2", c1);
        long r3 = commentOk(a, pid, "r3", c1);
        jdbc.update("update post_comments set created_at = '2026-01-01 00:00:00' where post_id = ?", pid);
        mvc.perform(get("/api/v1/posts/" + pid + "/comments").with(auth(a)))
                .andExpect(jsonPath("$.data[0].id").value(c1))
                .andExpect(jsonPath("$.data[1].id").value(c2))
                .andExpect(jsonPath("$.data[2].id").value(c3));
        mvc.perform(get("/api/v1/comments/" + c1 + "/replies").with(auth(a)))
                .andExpect(jsonPath("$.data[0].id").value(r1))
                .andExpect(jsonPath("$.data[1].id").value(r2))
                .andExpect(jsonPath("$.data[2].id").value(r3));
    }

    @Test
    void replyWaitingOnPostLockThenPostDeletedAnswers404NotDeadlock() throws Exception {
        String a = register("a@x.com");
        long pid = postIn(a, group(a));
        long top = commentOk(a, pid, "top", null);
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            tx.executeWithoutResult(status -> {
                jdbc.queryForList("select id from posts where id = ? for update", pid);
                Future<MvcResult> reply = pool.submit(() -> comment(a, pid, "late", top).andReturn());
                // The reply must be queued behind our row lock (LOCK IN SHARE MODE on the post), holding nothing else.
                await().atMost(10, TimeUnit.SECONDS).until(() -> jdbc.queryForObject(
                        "select count(*) from information_schema.INNODB_TRX where trx_state = 'LOCK WAIT' "
                                + "and trx_query like '%from posts%'", Integer.class) > 0);
                jdbc.update("delete from posts where id = ?", pid);
                // commit on leaving the template; the reply then resumes
                replyHolder[0] = reply;
            });
            MvcResult res = replyHolder[0].get(30, TimeUnit.SECONDS);
            int code = res.getResponse().getStatus();
            assertEquals(404, code, res.getResponse().getContentAsString());
            org.junit.jupiter.api.Assertions.assertTrue(res.getResponse().getContentAsString().contains("Post not found."));
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void replyToDeletedParentIs422OnParentCommentId() throws Exception {
        String a = register("a@x.com");
        long pid = postIn(a, group(a));
        long top = commentOk(a, pid, "top", null);
        jdbc.update("delete from post_comments where id = ?", top);
        comment(a, pid, "late", top).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.parentCommentId[0]").value("You can only reply to a comment on this post."));
    }

    @Test
    void deletingCommentRemovesRepliesAndLikes() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long pid = postIn(a, group(a));
        long keep = commentOk(a, pid, "keep", null);
        long c = commentOk(b, pid, "c", null);
        long r1 = commentOk(a, pid, "r1", c);
        commentOk(a, pid, "r2", c);
        like(a, c).andExpect(status().isOk());
        like(a, r1).andExpect(status().isOk());
        assertEquals(4, commentCount(a, pid));
        mvc.perform(delete("/api/v1/comments/" + c).with(auth(b))).andExpect(status().isOk());
        assertEquals(1, commentCount(a, pid));
        assertEquals(1, jdbc.queryForObject("select count(*) from post_comments where post_id = ?", Integer.class, pid));
        assertEquals(0, jdbc.queryForObject("select count(*) from comment_likes", Integer.class));
        mvc.perform(get("/api/v1/posts/" + pid + "/comments").with(auth(a)))
                .andExpect(jsonPath("$.data.length()").value(1)).andExpect(jsonPath("$.data[0].id").value(keep));
    }

    @Test
    void likeIsIdempotent() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long pid = postIn(a, group(a));
        long c = commentOk(a, pid, "c", null);
        long r = commentOk(a, pid, "r", c);
        like(a, c).andExpect(status().isOk());
        like(a, c).andExpect(status().isOk()).andExpect(jsonPath("$.data.likeCount").value(1))
                .andExpect(jsonPath("$.data.likedByMe").value(true));
        like(b, c).andExpect(jsonPath("$.data.likeCount").value(2));
        unlike(a, c).andExpect(jsonPath("$.data.likeCount").value(1)).andExpect(jsonPath("$.data.likedByMe").value(false));
        unlike(a, c).andExpect(status().isOk()).andExpect(jsonPath("$.data.likeCount").value(1));
        unlike(b, c).andExpect(jsonPath("$.data.likeCount").value(0));
        unlike(b, c).andExpect(status().isOk()).andExpect(jsonPath("$.data.likeCount").value(0));
        like(a, r).andExpect(status().isOk()).andExpect(jsonPath("$.data.likeCount").value(1));
        like(a, 999999L).andExpect(status().isNotFound());
    }

    @Test
    void postCommentCountIncludesReplies() throws Exception {
        String a = register("a@x.com");
        long pid = postIn(a, group(a));
        long c1 = commentOk(a, pid, "1", null);
        commentOk(a, pid, "2", null);
        for (int i = 0; i < 3; i++) commentOk(a, pid, "r" + i, c1);
        assertEquals(5, commentCount(a, pid));
    }

    @Test
    void blankCommentIs422() throws Exception {
        String a = register("a@x.com");
        long pid = postIn(a, group(a));
        comment(a, pid, "   ", null).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.body").exists());
        comment(a, pid, "x".repeat(2001), null).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.body[0]").value("Write a comment of up to 2000 characters."));
    }

    @Test
    void unknownPostIs404() throws Exception {
        String a = register("a@x.com");
        comment(a, 999999L, "hi", null).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/posts/999999/comments").with(auth(a))).andExpect(status().isNotFound());
    }

    @Test
    void commentListQueryCountDoesNotGrow() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long pid = postIn(a, group(a));
        for (int i = 0; i < 2; i++) seedRich(a, b, pid, i);
        statements(a, pid);
        long small = statements(a, pid);
        for (int i = 2; i < 8; i++) seedRich(a, b, pid, i);
        assertEquals(small, statements(a, pid));
        mvc.perform(get("/api/v1/posts/" + pid + "/comments").with(auth(a)))
                .andExpect(jsonPath("$.data.length()").value(8))
                .andExpect(jsonPath("$.data[0].replyCount").value(1))
                .andExpect(jsonPath("$.data[0].likeCount").value(2))
                .andExpect(jsonPath("$.data[0].likedByMe").value(true));
    }

    private void seedRich(String a, String b, long pid, int i) throws Exception {
        long c = commentOk(i % 2 == 0 ? a : b, pid, "c" + i, null);
        commentOk(b, pid, "r" + i, c);
        like(a, c);
        like(b, c);
    }

    private long statements(String token, long pid) throws Exception {
        for (ThreadPoolTaskExecutor ex : List.of(pushExecutor, socketExecutor)) {
            var pool = ex.getThreadPoolExecutor();
            await().atMost(java.time.Duration.ofSeconds(5)).until(() -> pool.getCompletedTaskCount() == pool.getTaskCount());
        }
        Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();
        boolean was = stats.isStatisticsEnabled();
        stats.setStatisticsEnabled(true);
        try {
            stats.clear();
            mvc.perform(get("/api/v1/posts/" + pid + "/comments").with(auth(token))).andExpect(status().isOk());
            return stats.getPrepareStatementCount();
        } finally {
            stats.setStatisticsEnabled(was);
        }
    }
}
