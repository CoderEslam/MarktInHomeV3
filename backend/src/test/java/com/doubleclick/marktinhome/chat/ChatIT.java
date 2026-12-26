package com.doubleclick.marktinhome.chat;

import com.doubleclick.marktinhome.support.ApiTestBase;
import com.doubleclick.marktinhome.upload.Upload;
import com.doubleclick.marktinhome.upload.UploadRepository;
import com.doubleclick.marktinhome.user.User;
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
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@RecordApplicationEvents
class ChatIT extends ApiTestBase {

    @Autowired UserRepository users;
    @Autowired UploadRepository uploads;
    @Autowired JdbcTemplate jdbc;
    @Autowired ApplicationEvents events;
    @Autowired EntityManagerFactory emf;
    @Autowired @Qualifier("pushExecutor") ThreadPoolTaskExecutor pushExecutor;
    @Autowired @Qualifier("socketExecutor") ThreadPoolTaskExecutor socketExecutor;
    @Autowired TransactionTemplate tx;
    @Autowired ConversationRepository conversations;
    @Autowired ConversationReadRepository reads;
    @Autowired MessageRepository messages;

    private long id(String email) {
        return users.findByEmailIgnoreCase(email).orElseThrow().getId();
    }

    private ResultActions send(String token, long to, Map<String, Object> body) throws Exception {
        return mvc.perform(post("/api/v1/conversations/" + to + "/messages").with(auth(token))
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
    }

    private JsonNode sendOk(String token, long to, Map<String, Object> body) throws Exception {
        String res = send(token, to, body).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readTree(res).get("data");
    }

    private long text(String token, long to, String body) throws Exception {
        return sendOk(token, to, Map.of("type", "TEXT", "body", body)).get("id").asLong();
    }

    private ResultActions history(String token, long other, String query) throws Exception {
        return mvc.perform(get("/api/v1/conversations/" + other + "/messages" + query).with(auth(token)));
    }

    private ResultActions read(String token, long other, long lastMessageId) throws Exception {
        return mvc.perform(post("/api/v1/conversations/" + other + "/read").with(auth(token))
                .contentType(MediaType.APPLICATION_JSON).content("{\"lastMessageId\":" + lastMessageId + "}"));
    }

    /** Stands in for POST /uploads: the row in uploads is what the media check reads. */
    private String uploaded(String email, String contentType) {
        String url = "/files/2026/12/" + email.hashCode() + "-" + contentType.replace('/', '-');
        uploads.save(new Upload(id(email), url, contentType, 67L));
        return url;
    }

    private void rename(String email, String name) {
        User u = users.findByEmailIgnoreCase(email).orElseThrow();
        u.setName(name);
        users.save(u);
    }

    @Test
    void firstMessageCreatesConversation() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long aId = id("a@x.com");
        long bId = id("b@x.com");

        send(a, bId, Map.of("type", "TEXT", "body", "hi"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.type").value("TEXT"))
                .andExpect(jsonPath("$.data.body").value("hi"))
                .andExpect(jsonPath("$.data.senderId").value(aId))
                .andExpect(jsonPath("$.data.deleted").value(false))
                .andExpect(jsonPath("$.data.replyTo").value(nullValue()))
                .andExpect(jsonPath("$.data.createdAt").isNotEmpty());

        mvc.perform(get("/api/v1/conversations").with(auth(b)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].otherUser.id").value(aId))
                .andExpect(jsonPath("$.data[0].otherUser.name").value("Test User"))
                .andExpect(jsonPath("$.data[0].otherUser.online").value(false))
                .andExpect(jsonPath("$.data[0].lastMessage.body").value("hi"))
                .andExpect(jsonPath("$.data[0].unreadCount").value(1))
                .andExpect(jsonPath("$.data[0].lastMessageAt").isNotEmpty())
                .andExpect(jsonPath("$.meta.total").value(1));
        mvc.perform(get("/api/v1/conversations").with(auth(a)))
                .andExpect(jsonPath("$.data[0].otherUser.id").value(bId))
                .andExpect(jsonPath("$.data[0].unreadCount").value(0));
        mvc.perform(get("/api/v1/conversations/unread-count").with(auth(b)))
                .andExpect(jsonPath("$.data.conversations").value(1));
        mvc.perform(get("/api/v1/conversations/unread-count").with(auth(a)))
                .andExpect(jsonPath("$.data.conversations").value(0));
        assertEquals(1, events.stream(MessageSentEvent.class).count());
    }

    @Test
    void resendingSameClientIdReturnsSameMessage() throws Exception {
        String a = register("a@x.com");
        register("b@x.com");
        long bId = id("b@x.com");
        Map<String, Object> body = Map.of("type", "TEXT", "body", "hello", "clientId", "c-1");

        JsonNode first = sendOk(a, bId, body);
        JsonNode second = sendOk(a, bId, body);

        assertEquals(first.get("id").asLong(), second.get("id").asLong());
        assertEquals("c-1", second.get("clientId").asString());
        assertEquals(1, jdbc.queryForObject("select count(*) from messages", Integer.class));
        assertEquals(1, events.stream(MessageSentEvent.class).count());
    }

    @Test
    void concurrentResendsStoreOneMessage() throws Exception {
        String a = register("a@x.com");
        register("b@x.com");
        long bId = id("b@x.com");
        text(a, bId, "warm-up");
        List<Integer> codes = new ArrayList<>();
        HashSet<Long> ids = new HashSet<>();
        race(4, () -> send(a, bId, Map.of("type", "TEXT", "body", "again", "clientId", "c-race")).andReturn(),
                r -> {
                    codes.add(r.getResponse().getStatus());
                    ids.add(json.readTree(r.getResponse().getContentAsString()).get("data").get("id").asLong());
                });
        assertEquals(List.of(200, 200, 200, 200), codes);
        assertEquals(1, ids.size());
        assertEquals(1, jdbc.queryForObject("select count(*) from messages where client_id = 'c-race'", Integer.class));
    }

    @Test
    void concurrentFirstMessagesShareOneConversation() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long aId = id("a@x.com");
        long bId = id("b@x.com");
        List<Integer> codes = new ArrayList<>();
        String[] tokens = {a, b, a, b};
        long[] targets = {bId, aId, bId, aId};
        java.util.concurrent.atomic.AtomicInteger next = new java.util.concurrent.atomic.AtomicInteger();
        race(4, () -> {
            int i = next.getAndIncrement();
            return send(tokens[i], targets[i], Map.of("type", "TEXT", "body", "first " + i)).andReturn();
        }, r -> codes.add(r.getResponse().getStatus()));
        assertEquals(List.of(200, 200, 200, 200), codes);
        assertEquals(1, jdbc.queryForObject("select count(*) from conversations", Integer.class));
        assertEquals(4, jdbc.queryForObject("select count(*) from messages", Integer.class));
    }

    interface Call {
        org.springframework.test.web.servlet.MvcResult run() throws Exception;
    }

    interface Check {
        void accept(org.springframework.test.web.servlet.MvcResult r) throws Exception;
    }

    private void race(int n, Call call, Check check) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(n);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<org.springframework.test.web.servlet.MvcResult>> results = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            results.add(pool.submit(() -> {
                go.await();
                return call.run();
            }));
        }
        go.countDown();
        for (Future<org.springframework.test.web.servlet.MvcResult> f : results) {
            check.accept(f.get(30, TimeUnit.SECONDS));
        }
        pool.shutdown();
    }

    @Test
    void historyPagesBackwardsOldestFirst() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long aId = id("a@x.com");
        long bId = id("b@x.com");
        List<Long> ids = new ArrayList<>();
        for (int i = 1; i <= 35; i++) {
            ids.add(i % 2 == 0 ? text(b, aId, "m" + i) : text(a, bId, "m" + i));
        }

        String page = history(b, aId, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.messages.length()").value(30))
                .andExpect(jsonPath("$.data.messages[0].body").value("m6"))
                .andExpect(jsonPath("$.data.messages[29].body").value("m35"))
                .andExpect(jsonPath("$.data.hasMore").value(true))
                .andReturn().getResponse().getContentAsString();
        long firstId = json.readTree(page).get("data").get("messages").get(0).get("id").asLong();
        assertEquals(ids.get(5), firstId);

        history(b, aId, "?before=" + firstId)
                .andExpect(jsonPath("$.data.messages.length()").value(5))
                .andExpect(jsonPath("$.data.messages[0].body").value("m1"))
                .andExpect(jsonPath("$.data.messages[4].body").value("m5"))
                .andExpect(jsonPath("$.data.hasMore").value(false));

        history(b, aId, "?after=" + ids.get(32))
                .andExpect(jsonPath("$.data.messages.length()").value(2))
                .andExpect(jsonPath("$.data.messages[0].body").value("m34"))
                .andExpect(jsonPath("$.data.messages[1].body").value("m35"))
                .andExpect(jsonPath("$.data.hasMore").value(false));

        history(b, aId, "?limit=10")
                .andExpect(jsonPath("$.data.messages.length()").value(10))
                .andExpect(jsonPath("$.data.messages[0].body").value("m26"));
        history(b, aId, "?limit=500")
                .andExpect(jsonPath("$.data.messages.length()").value(35))
                .andExpect(jsonPath("$.data.hasMore").value(false));
        history(b, aId, "?before=" + firstId + "&after=" + firstId)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.after").exists());
    }

    @Test
    void readMovesForwardOnly() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long aId = id("a@x.com");
        long bId = id("b@x.com");
        text(a, bId, "one");
        long id2 = text(a, bId, "two");
        long id3 = text(a, bId, "three");

        read(b, aId, id3).andExpect(status().isOk()).andExpect(jsonPath("$.data").value(nullValue()));
        read(b, aId, id2).andExpect(status().isOk());

        history(a, bId, "").andExpect(jsonPath("$.data.otherLastReadMessageId").value(id3));
        mvc.perform(get("/api/v1/conversations").with(auth(b)))
                .andExpect(jsonPath("$.data[0].unreadCount").value(0));
        mvc.perform(get("/api/v1/conversations/unread-count").with(auth(b)))
                .andExpect(jsonPath("$.data.conversations").value(0));
        // A's sends move A's own pointer too; B's reads are the subject here.
        List<ConversationReadEvent> reads = events.stream(ConversationReadEvent.class)
                .filter(e -> e.readerId() == bId).toList();
        assertEquals(1, reads.size());
        assertEquals(bId, reads.get(0).readerId());
        assertEquals(id3, reads.get(0).lastMessageId());

        // A message from another conversation can't be marked read here.
        register("c@x.com");
        long foreign = text(a, id("c@x.com"), "to c");
        read(b, aId, foreign)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.lastMessageId").exists());
    }

    @Test
    void replyPublishesReadEventForTheSender() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long aId = id("a@x.com");
        long bId = id("b@x.com");
        text(a, bId, "one");
        text(a, bId, "two");

        long reply = text(b, aId, "back");

        List<ConversationReadEvent> byB = events.stream(ConversationReadEvent.class)
                .filter(e -> e.readerId() == bId).toList();
        assertEquals(1, byB.size());
        assertEquals(reply, byB.get(0).lastMessageId());
    }

    @Test
    void foreignMediaUrlIs422() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long aId = id("a@x.com");
        long bId = id("b@x.com");
        String url = uploaded("a@x.com", "image/png");

        send(b, aId, Map.of("type", "IMAGE", "mediaUrl", url))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.mediaUrl[0]").value("Upload the file first."));
        send(a, bId, Map.of("type", "VIDEO", "mediaUrl", url))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.mediaUrl[0]").value("Upload the file first."));
        send(a, bId, Map.of("type", "IMAGE"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.mediaUrl").exists());
        assertEquals(0, jdbc.queryForObject("select count(*) from messages", Integer.class));

        send(a, bId, Map.of("type", "IMAGE", "mediaUrl", url))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mediaUrl").value(url));
    }

    @Test
    void fileAndVoiceMediaAccepted() throws Exception {
        String a = register("a@x.com");
        register("b@x.com");
        long bId = id("b@x.com");
        String pdf = uploaded("a@x.com", "application/pdf");
        String voice = uploaded("a@x.com", "audio/mp4");

        send(a, bId, Map.of("type", "FILE", "mediaUrl", pdf, "body", "invoice.pdf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.body").value("invoice.pdf"));
        send(a, bId, Map.of("type", "FILE", "mediaUrl", pdf))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.body").exists());
        send(a, bId, Map.of("type", "VOICE", "mediaUrl", voice)).andExpect(status().isOk());
        send(a, bId, Map.of("type", "TEXT", "body", "   "))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.body").exists());
    }

    @Test
    void replyFromOtherConversationIs422() throws Exception {
        String a = register("a@x.com");
        register("b@x.com");
        register("c@x.com");
        long bId = id("b@x.com");
        long inAc = text(a, id("c@x.com"), "for c");

        send(a, bId, Map.of("type", "TEXT", "body", "re", "replyToId", inAc))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.replyToId").exists());
        send(a, bId, Map.of("type", "TEXT", "body", "re", "replyToId", 999999))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.replyToId").exists());
        assertEquals(1, jdbc.queryForObject("select count(*) from messages", Integer.class));
    }

    @Test
    void replyCarriesPreview() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long aId = id("a@x.com");
        long bId = id("b@x.com");
        long photo = sendOk(a, bId, Map.of("type", "IMAGE", "mediaUrl", uploaded("a@x.com", "image/jpeg")))
                .get("id").asLong();

        send(b, aId, Map.of("type", "TEXT", "body", "nice", "replyToId", photo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.replyTo.id").value(photo))
                .andExpect(jsonPath("$.data.replyTo.senderId").value(aId))
                .andExpect(jsonPath("$.data.replyTo.type").value("IMAGE"))
                .andExpect(jsonPath("$.data.replyTo.preview").value("Photo"))
                .andExpect(jsonPath("$.data.replyTo.deleted").value(false));
        history(a, bId, "")
                .andExpect(jsonPath("$.data.messages[1].replyTo.preview").value("Photo"));
    }

    @Test
    void deletedMessageHidesContent() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long aId = id("a@x.com");
        long bId = id("b@x.com");
        long msg = sendOk(a, bId, Map.of("type", "IMAGE", "mediaUrl", uploaded("a@x.com", "image/png")))
                .get("id").asLong();

        mvc.perform(delete("/api/v1/messages/" + msg).with(auth(b)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Message not found."));
        mvc.perform(delete("/api/v1/messages/" + msg).with(auth(a)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(nullValue()));
        mvc.perform(delete("/api/v1/messages/" + msg).with(auth(a))).andExpect(status().isOk());

        history(b, aId, "")
                .andExpect(jsonPath("$.data.messages[0].deleted").value(true))
                .andExpect(jsonPath("$.data.messages[0].type").value("IMAGE"))
                .andExpect(jsonPath("$.data.messages[0].body").value(nullValue()))
                .andExpect(jsonPath("$.data.messages[0].mediaUrl").value(nullValue()));
        send(b, aId, Map.of("type", "TEXT", "body", "what?", "replyToId", msg))
                .andExpect(jsonPath("$.data.replyTo.preview").value("This message was deleted"))
                .andExpect(jsonPath("$.data.replyTo.deleted").value(true));
        assertEquals(1, events.stream(MessageDeletedEvent.class).count());
    }

    @Test
    void contactAndLocationValidated() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long aId = id("a@x.com");
        long bId = id("b@x.com");

        send(a, bId, Map.of("type", "LOCATION", "body", "30.05,31.23"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.body").value("30.05,31.23"));
        send(a, bId, Map.of("type", "LOCATION", "body", "200,1"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.body").exists());
        send(a, bId, Map.of("type", "LOCATION", "body", "north"))
                .andExpect(status().isUnprocessableContent());

        long contact = sendOk(a, bId, Map.of("type", "CONTACT", "body", "{\"name\":\"Sam\",\"phone\":\"0100\"}"))
                .get("id").asLong();
        send(a, bId, Map.of("type", "CONTACT", "body", "not json"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.body").exists());
        send(a, bId, Map.of("type", "CONTACT", "body", "{\"name\":\"Sam\"}"))
                .andExpect(status().isUnprocessableContent());

        send(b, aId, Map.of("type", "TEXT", "body", "ok", "replyToId", contact))
                .andExpect(jsonPath("$.data.replyTo.preview").value("Sam"));
    }

    @Test
    void cannotMessageSelf() throws Exception {
        String a = register("a@x.com");
        send(a, id("a@x.com"), Map.of("type", "TEXT", "body", "me"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.userId[0]").value("You can't message yourself."));
    }

    @Test
    void unknownUserIs404() throws Exception {
        String a = register("a@x.com");
        register("b@x.com");
        send(a, 999999, Map.of("type", "TEXT", "body", "hi"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("User not found."));
        history(a, 999999, "").andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/users/999999").with(auth(a)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("User not found."));

        history(a, id("b@x.com"), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.messages.length()").value(0))
                .andExpect(jsonPath("$.data.hasMore").value(false))
                .andExpect(jsonPath("$.data.otherLastReadMessageId").value(nullValue()));
    }

    @Test
    void usersListExcludesMeAndSearches() throws Exception {
        String me = register("me@x.com");
        register("alice@x.com");
        register("bob@x.com");
        rename("alice@x.com", "Alice");
        rename("bob@x.com", "Bob");

        mvc.perform(get("/api/v1/users?query=ali").with(auth(me)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].name").value("Alice"))
                .andExpect(jsonPath("$.meta.total").value(1));
        mvc.perform(get("/api/v1/users").with(auth(me)))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].name").value("Alice"))
                .andExpect(jsonPath("$.data[1].name").value("Bob"));
        mvc.perform(get("/api/v1/users?query=%25").with(auth(me)))
                .andExpect(jsonPath("$.data.length()").value(0));

        long bobId = id("bob@x.com");
        mvc.perform(get("/api/v1/users/" + bobId).with(auth(me)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(bobId))
                .andExpect(jsonPath("$.data.name").value("Bob"))
                .andExpect(jsonPath("$.data.online").value(false))
                .andExpect(jsonPath("$.data.lastSeenAt").value(nullValue()));
    }

    @Test
    void usersSearchMatchesEveryWordInNameOrEmail() throws Exception {
        String me = register("me@x.com");
        register("alice@x.com");
        register("bob@x.com");
        register("a_b@x.com");
        register("axb@x.com");
        rename("alice@x.com", "Alice Smith");
        rename("bob@x.com", "Bob Smith");
        rename("a_b@x.com", "Underscore");
        rename("axb@x.com", "Axb");

        mvc.perform(get("/api/v1/users").param("query", "SMITH ali").with(auth(me)))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].name").value("Alice Smith"));
        mvc.perform(get("/api/v1/users").param("query", "smith").with(auth(me)))
                .andExpect(jsonPath("$.meta.total").value(2));
        // A word may match the email instead of the name.
        mvc.perform(get("/api/v1/users").param("query", "smith bob@").with(auth(me)))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].name").value("Bob Smith"));
        mvc.perform(get("/api/v1/users").param("query", "smith carol").with(auth(me)))
                .andExpect(jsonPath("$.data.length()").value(0));
        // _ is literal: "a_b" matches a_b@x.com only, not "Axb" / axb@x.com.
        mvc.perform(get("/api/v1/users").param("query", "a_b").with(auth(me)))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].name").value("Underscore"));
        mvc.perform(get("/api/v1/users").param("query", "  ").with(auth(me)))
                .andExpect(jsonPath("$.meta.total").value(4));
    }

    /** The repository results the service branches on mean exactly what their names say. */
    @Test
    void upsertResultsAreExplicit() throws Exception {
        register("a@x.com");
        register("b@x.com");
        long aId = id("a@x.com");
        long bId = id("b@x.com");
        Instant now = Instant.now();

        long conv = tx.execute(s -> conversations.insertIfAbsent(aId, bId));
        assertEquals(conv, (long) tx.execute(s -> conversations.insertIfAbsent(aId, bId)));
        assertEquals(1, jdbc.queryForObject("select count(*) from conversations", Integer.class));

        Optional<Long> m1 = tx.execute(s -> messages.insertUnlessDuplicate(conv, aId, "TEXT", "x", null, null, "k-1", now));
        Optional<Long> again = tx.execute(s -> messages.insertUnlessDuplicate(conv, aId, "TEXT", "y", null, null, "k-1", now));
        Optional<Long> noKey1 = tx.execute(s -> messages.insertUnlessDuplicate(conv, aId, "TEXT", "z", null, null, null, now));
        Optional<Long> noKey2 = tx.execute(s -> messages.insertUnlessDuplicate(conv, aId, "TEXT", "z", null, null, null, now));
        assertEquals(true, m1.isPresent());
        assertEquals(Optional.empty(), again);
        assertEquals(true, noKey1.isPresent() && noKey2.isPresent() && !noKey1.equals(noKey2));
        assertEquals(m1.get(), tx.execute(s -> messages.findCommittedBySenderIdAndClientId(aId, "k-1")).orElseThrow().getId());
        assertEquals(3, jdbc.queryForObject("select count(*) from messages", Integer.class));

        long first = m1.get();
        long later = noKey2.get();
        assertEquals(1, (int) tx.execute(s -> reads.advance(conv, bId, first)), "first read inserts: moved");
        assertEquals(0, (int) tx.execute(s -> reads.advance(conv, bId, first)), "same id: not moved");
        assertEquals(1, (int) tx.execute(s -> reads.advance(conv, bId, later)), "later id: moved");
        assertEquals(0, (int) tx.execute(s -> reads.advance(conv, bId, first)), "earlier id: not moved");
        assertEquals(later, jdbc.queryForObject(
                "select last_read_message_id from conversation_reads where user_id = ?", Long.class, bId));
    }

    @Test
    void conversationListQueryCountDoesNotGrow() throws Exception {
        String me = register("me@x.com");
        long meId = id("me@x.com");
        List<String> others = new ArrayList<>();
        for (int i = 0; i < 8; i++) others.add(register("u" + i + "@x.com"));
        for (int i = 0; i < 2; i++) text(others.get(i), meId, "hi " + i);
        statements(me); // the token's first use also slides its expiry; measure after that
        long small = statements(me);
        for (int i = 2; i < 8; i++) text(others.get(i), meId, "hi " + i);
        assertEquals(small, statements(me));
        mvc.perform(get("/api/v1/conversations").with(auth(me)))
                .andExpect(jsonPath("$.data.length()").value(8))
                .andExpect(jsonPath("$.data[0].lastMessage.body").value("hi 7"));
    }

    private long statements(String token) throws Exception {
        // Statistics are global: let the after-commit push and frame work of earlier sends finish first.
        for (ThreadPoolTaskExecutor ex : List.of(pushExecutor, socketExecutor)) {
            var pool = ex.getThreadPoolExecutor();
            await().atMost(java.time.Duration.ofSeconds(5)).until(() -> pool.getCompletedTaskCount() == pool.getTaskCount());
        }
        Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();
        boolean was = stats.isStatisticsEnabled();
        stats.setStatisticsEnabled(true);
        try {
            stats.clear();
            mvc.perform(get("/api/v1/conversations").with(auth(token))).andExpect(status().isOk());
            return stats.getPrepareStatementCount();
        } finally {
            stats.setStatisticsEnabled(was);
        }
    }

    @Test
    void chatNeedsAuth() throws Exception {
        mvc.perform(get("/api/v1/conversations")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/users")).andExpect(status().isUnauthorized());
    }
}
