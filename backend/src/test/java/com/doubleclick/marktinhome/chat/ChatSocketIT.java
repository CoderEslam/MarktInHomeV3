package com.doubleclick.marktinhome.chat;

import com.doubleclick.marktinhome.auth.ResetCodeSender;
import com.doubleclick.marktinhome.support.ApiTestBase;
import com.doubleclick.marktinhome.support.FakePushSender;
import com.doubleclick.marktinhome.upload.Upload;
import com.doubleclick.marktinhome.upload.UploadRepository;
import com.doubleclick.marktinhome.user.User;
import com.doubleclick.marktinhome.user.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.JsonNode;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

/** Real Tomcat and real sockets: frames, presence, typing, read receipts and chat pushes. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ChatSocketIT extends ApiTestBase {

    private static final Duration WAIT = Duration.ofSeconds(5);

    @LocalServerPort int port;
    @Autowired UserRepository users;
    @Autowired UploadRepository uploads;
    @Autowired MessageRepository messages;
    @Autowired ConversationRepository conversations;
    @Autowired FakePushSender fakePush;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;
    @MockitoBean ResetCodeSender resetCodes;
    @Autowired org.springframework.context.ApplicationEventPublisher publisher;
    @Autowired @org.springframework.beans.factory.annotation.Qualifier("pushExecutor")
    org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor pushExecutor;

    private final HttpClient http = HttpClient.newHttpClient();
    private final StandardWebSocketClient wsClient = new StandardWebSocketClient();
    private final List<WebSocketSession> opened = new CopyOnWriteArrayList<>();

    /** One client socket and every text frame it received, in order. */
    private record Client(WebSocketSession session, BlockingQueue<String> frames) {
        void send(String frame) throws Exception {
            session.sendMessage(new TextMessage(frame));
        }
    }

    @AfterEach
    void closeSockets() throws Exception {
        for (WebSocketSession s : opened) {
            if (s.isOpen()) s.close();
        }
        opened.clear();
        // Presence settles before the next test truncates and reuses user ids.
        await().atMost(WAIT).until(() -> onlineUsers() == 0);
    }

    // ---- helpers ----

    private int onlineUsers() {
        return jdbc.queryForObject("select count(*) from users where status = 'ONLINE'", Integer.class);
    }

    private boolean isOnlineInDb(long userId) {
        return "ONLINE".equals(jdbc.queryForObject("select status from users where id = ?", String.class, userId));
    }

    private long id(String email) {
        return users.findByEmailIgnoreCase(email).orElseThrow().getId();
    }

    private void rename(String email, String name) {
        User u = users.findByEmailIgnoreCase(email).orElseThrow();
        u.setName(name);
        users.save(u);
    }

    private Client connect(String token) throws Exception {
        BlockingQueue<String> frames = new LinkedBlockingQueue<>();
        WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
        headers.setSecWebSocketProtocol(List.of("bearer", token));
        WebSocketSession session = wsClient.execute(new TextWebSocketHandler() {
            @Override
            protected void handleTextMessage(WebSocketSession s, TextMessage message) {
                frames.add(message.getPayload());
            }
        }, headers, URI.create("ws://localhost:" + port + "/ws")).get(5, TimeUnit.SECONDS);
        opened.add(session);
        return new Client(session, frames);
    }

    /** Connects and waits until the server registered the socket (the user's status turns ONLINE after that). */
    private Client connectAs(String token, long userId) throws Exception {
        Client c = connect(token);
        await().atMost(WAIT).until(() -> isOnlineInDb(userId));
        return c;
    }

    /** Waits for the first frame matching the predicate; frames before it are skipped. */
    private JsonNode nextFrame(Client c, Predicate<JsonNode> match) {
        AtomicReference<JsonNode> found = new AtomicReference<>();
        await().atMost(WAIT).pollInterval(Duration.ofMillis(20)).until(() -> {
            String raw;
            while ((raw = c.frames().poll()) != null) {
                JsonNode n = json.readTree(raw);
                if (match.test(n)) {
                    found.set(n);
                    return true;
                }
            }
            return false;
        });
        return found.get();
    }

    private static Predicate<JsonNode> type(String type) {
        return n -> type.equals(n.path("type").asString());
    }

    private List<JsonNode> drain(Client c) {
        List<JsonNode> all = new ArrayList<>();
        String raw;
        while ((raw = c.frames().poll()) != null) all.add(json.readTree(raw));
        return all;
    }

    /**
     * A bare WebSocket handshake over a plain TCP socket, returning the HTTP status line. After a 101 the socket
     * is left open and never read: a peer that never answers pings, like a phone that vanished.
     */
    private String rawHandshake(Socket socket, String token) throws Exception {
        byte[] key = new byte[16];
        new SecureRandom().nextBytes(key);
        String request = "GET /ws HTTP/1.1\r\nHost: localhost:" + port + "\r\nUpgrade: websocket\r\n"
                + "Connection: Upgrade\r\nSec-WebSocket-Key: " + Base64.getEncoder().encodeToString(key) + "\r\n"
                + "Sec-WebSocket-Version: 13\r\nSec-WebSocket-Protocol: bearer, " + token + "\r\n\r\n";
        socket.setSoTimeout(5000);
        OutputStream out = socket.getOutputStream();
        out.write(request.getBytes(StandardCharsets.US_ASCII));
        out.flush();
        InputStream in = socket.getInputStream();
        ByteArrayOutputStream line = new ByteArrayOutputStream();
        for (int b; (b = in.read()) != -1 && b != '\n'; ) {
            if (b != '\r') line.write(b);
        }
        return line.toString(StandardCharsets.US_ASCII);
    }

    private HttpResponse<String> rest(String method, String path, String token, String body) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        if (token != null) b.header("Authorization", "Bearer " + token);
        if (body != null) b.header("Content-Type", "application/json");
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private JsonNode restOk(String method, String path, String token, String body) throws Exception {
        HttpResponse<String> r = rest(method, path, token, body);
        assertEquals(200, r.statusCode(), r.body());
        return json.readTree(r.body()).get("data");
    }

    private long sendText(String token, long to, String text) throws Exception {
        String body = json.writeValueAsString(Map.of("type", "TEXT", "body", text));
        return restOk("POST", "/api/v1/conversations/" + to + "/messages", token, body).get("id").asLong();
    }

    // ---- tests ----

    @Test
    void handshakeEchoesBearerProtocol() throws Exception {
        String a = register("a@x.com");
        Client c = connect(a);
        assertTrue(c.session().isOpen());
        assertEquals("bearer", c.session().getAcceptedProtocol());
    }

    @Test
    void badTokenIsRefused() throws Exception {
        try (Socket raw = new Socket("localhost", port)) {
            assertEquals("HTTP/1.1 401", rawHandshake(raw, "nope").trim().substring(0, 12));
        }
        Exception e = assertThrows(Exception.class, () -> connect("nope"));
        assertTrue(String.valueOf(e.getMessage()).contains("[401]"), String.valueOf(e.getMessage()));
    }

    @Test
    void silentSocketIsDroppedAndUserGoesOffline() throws Exception {
        String a = register("a@x.com");
        long aId = id("a@x.com");
        try (Socket raw = new Socket("localhost", port)) {
            assertEquals("HTTP/1.1 101", rawHandshake(raw, a).trim().substring(0, 12));
            await().atMost(WAIT).until(() -> isOnlineInDb(aId));
            // Test profile: pings every 0.5 s, dropped after 3 s without an answer.
            await().atMost(Duration.ofSeconds(10)).until(() -> !isOnlineInDb(aId));
            assertNotNull(jdbc.queryForObject("select last_seen_at from users where id = ?", java.time.OffsetDateTime.class, aId));
        }
    }

    @Test
    void answeringSocketOutlivesTheIdleTimeout() throws Exception {
        String a = register("a@x.com");
        Client c = connectAs(a, id("a@x.com"));
        // The client only pongs (automatically) and never sends a frame; it must stay past the 3 s timeout.
        await().during(Duration.ofSeconds(4)).atMost(Duration.ofSeconds(5)).until(() -> c.session().isOpen());
        assertTrue(isOnlineInDb(id("a@x.com")));
    }

    @Test
    void passwordResetClosesAllSockets() throws Exception {
        String first = register("a@x.com");
        String second = restOk("POST", "/api/v1/auth/login", null,
                "{\"email\":\"a@x.com\",\"password\":\"password123\"}").get("accessToken").asString();
        Client one = connectAs(first, id("a@x.com"));
        Client two = connect(second);

        restOk("POST", "/api/v1/auth/forgot-password", null, "{\"email\":\"a@x.com\"}");
        org.mockito.ArgumentCaptor<String> code = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(resetCodes).send(eq("a@x.com"), code.capture());
        restOk("POST", "/api/v1/auth/reset-password", null,
                "{\"email\":\"a@x.com\",\"code\":\"" + code.getValue() + "\",\"password\":\"newpassword1\"}");

        await().atMost(WAIT).until(() -> !one.session().isOpen() && !two.session().isOpen());
        await().atMost(WAIT).until(() -> !isOnlineInDb(id("a@x.com")));
    }

    @Test
    void passwordResetDeletesEveryDeviceTokenOfTheUser() throws Exception {
        String first = register("a@x.com");
        String second = restOk("POST", "/api/v1/auth/login", null,
                "{\"email\":\"a@x.com\",\"password\":\"password123\"}").get("accessToken").asString();
        String other = register("b@x.com");
        restOk("POST", "/api/v1/me/devices", first, "{\"token\":\"a-phone\",\"platform\":\"android\"}");
        restOk("POST", "/api/v1/me/devices", second, "{\"token\":\"a-tablet\",\"platform\":\"android\"}");
        restOk("POST", "/api/v1/me/devices", other, "{\"token\":\"b-phone\",\"platform\":\"android\"}");

        restOk("POST", "/api/v1/auth/forgot-password", null, "{\"email\":\"a@x.com\"}");
        org.mockito.ArgumentCaptor<String> code = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(resetCodes).send(eq("a@x.com"), code.capture());
        restOk("POST", "/api/v1/auth/reset-password", null,
                "{\"email\":\"a@x.com\",\"code\":\"" + code.getValue() + "\",\"password\":\"newpassword1\"}");

        assertEquals(0, jdbc.queryForObject("select count(*) from device_tokens where user_id = ?",
                Integer.class, id("a@x.com")));
        assertEquals(List.of("b-phone"), jdbc.queryForList("select token from device_tokens", String.class));
    }

    @Test
    void restMessageArrivesLiveOnBothSides() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long aId = id("a@x.com");
        long bId = id("b@x.com");
        Client ca = connectAs(a, aId);
        Client cb = connectAs(b, bId);

        long msgId = sendText(a, bId, "hi");

        JsonNode atB = nextFrame(cb, type("message"));
        assertEquals("hi", atB.get("message").get("body").asString());
        assertEquals(msgId, atB.get("message").get("id").asLong());
        assertEquals(aId, atB.get("message").get("senderId").asLong());
        JsonNode atA = nextFrame(ca, type("message"));
        assertEquals("hi", atA.get("message").get("body").asString());
    }

    @Test
    void typingIsForwardedAndThrottled() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long aId = id("a@x.com");
        long bId = id("b@x.com");
        Client ca = connectAs(a, aId);
        Client cb = connectAs(b, bId);

        ca.send("{\"type\":\"typing\",\"toUserId\":" + bId + "}");
        ca.send("{\"type\":\"typing\",\"toUserId\":" + bId + "}");
        ca.send("{\"type\":\"typing\",\"toUserId\":" + aId + "}"); // to yourself: ignored
        Thread.sleep(1000);

        List<JsonNode> typing = drain(cb).stream().filter(type("typing")).toList();
        assertEquals(1, typing.size(), typing.toString());
        assertEquals(aId, typing.get(0).get("fromUserId").asLong());
        assertTrue(drain(ca).stream().noneMatch(type("typing")));
    }

    @Test
    void readFrameReachesBothSidesAndJunkIsIgnored() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long aId = id("a@x.com");
        long bId = id("b@x.com");
        long msgId = sendText(a, bId, "hi");
        Client ca = connectAs(a, aId);
        Client cb = connectAs(b, bId);

        cb.send("not json");
        cb.send("{\"type\":\"dance\"}");
        cb.send("{\"type\":\"read\",\"userId\":" + aId + ",\"lastMessageId\":999999}"); // not in the conversation
        cb.send("{\"type\":\"read\",\"userId\":" + aId + ",\"lastMessageId\":" + msgId + "}");

        // A's own send also moved A's read pointer; only B's read is of interest here.
        Predicate<JsonNode> readByB = type("read").and(n -> n.path("userId").asLong() == bId);
        JsonNode atA = nextFrame(ca, readByB);
        assertEquals(bId, atA.get("userId").asLong());
        assertEquals(msgId, atA.get("lastMessageId").asLong());
        assertTrue(atA.get("conversationId").asLong() > 0);
        JsonNode atB = nextFrame(cb, readByB);
        assertEquals(msgId, atB.get("lastMessageId").asLong());
        assertTrue(cb.session().isOpen());
        assertEquals(0, restOk("GET", "/api/v1/conversations/unread-count", b, null).get("conversations").asInt());
    }

    @Test
    void presenceBroadcastToPartners() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long aId = id("a@x.com");
        long bId = id("b@x.com");
        sendText(a, bId, "hi");
        Client cb = connectAs(b, bId);

        Client ca = connectAs(a, aId);
        JsonNode online = nextFrame(cb, type("presence"));
        assertEquals(aId, online.get("userId").asLong());
        assertTrue(online.get("online").asBoolean());

        ca.session().close();
        JsonNode offline = nextFrame(cb, type("presence").and(n -> !n.get("online").asBoolean()));
        assertEquals(aId, offline.get("userId").asLong());
        assertFalse(offline.get("lastSeenAt").isNull());
        assertFalse(restOk("GET", "/api/v1/users/" + aId, b, null).get("online").asBoolean());
    }

    @Test
    void logoutClosesSocketAndBlocksReconnect() throws Exception {
        String a = register("a@x.com");
        Client c = connectAs(a, id("a@x.com"));

        restOk("POST", "/api/v1/auth/logout", a, null);

        await().atMost(WAIT).until(() -> !c.session().isOpen());
        Exception e = assertThrows(Exception.class, () -> connect(a));
        assertTrue(String.valueOf(e.getMessage()).contains("[401]"), String.valueOf(e.getMessage()));
    }

    @Test
    void offlineRecipientGetsPushOnlineDoesNot() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        rename("a@x.com", "Alice");
        long aId = id("a@x.com");
        long bId = id("b@x.com");
        restOk("POST", "/api/v1/me/devices", b, "{\"token\":\"b-tok\",\"platform\":\"android\"}");

        long msgId = sendText(a, bId, "hi");

        await().atMost(WAIT).until(() -> fakePush.sent().size() == 1);
        FakePushSender.Sent sent = fakePush.sent().get(0);
        assertEquals(List.of("b-tok"), sent.tokens());
        assertEquals("CHAT", sent.push().category());
        assertEquals("Alice", sent.push().title());
        assertEquals("hi", sent.push().body());
        assertEquals("chat", sent.push().channelId());
        assertEquals("new_message", sent.push().data().get("action"));
        assertEquals("CHAT", sent.push().data().get("category"));
        assertEquals(String.valueOf(aId), sent.push().data().get("sender_id"));
        assertEquals("Alice", sent.push().data().get("sender_name"));
        assertEquals(String.valueOf(msgId), sent.push().data().get("message_id"));
        assertNotNull(sent.push().data().get("conversation_id"));

        Client cb = connectAs(b, bId);
        sendText(a, bId, "again");
        nextFrame(cb, type("message"));
        Thread.sleep(1000);
        assertEquals(1, fakePush.sent().size());
    }

    @Test
    void messageDeletedBeforeItsPushIsNotPushed() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long bId = id("b@x.com");
        long gone = sendText(a, bId, "oops"); // b has no device yet: no push
        restOk("DELETE", "/api/v1/messages/" + gone, a, null);
        long kept = sendText(a, bId, "kept");
        restOk("POST", "/api/v1/me/devices", b, "{\"token\":\"b-tok\",\"platform\":\"android\"}");
        var pool = pushExecutor.getThreadPoolExecutor();
        await().atMost(WAIT).until(() -> pool.getCompletedTaskCount() == pool.getTaskCount());
        fakePush.clear();

        // Replays the sends' events, as if both pushes were still queued when the first message was deleted.
        tx.executeWithoutResult(st -> {
            publisher.publishEvent(new MessageSentEvent(gone));
            publisher.publishEvent(new MessageSentEvent(kept));
        });

        await().atMost(WAIT).until(() -> pool.getCompletedTaskCount() == pool.getTaskCount() && !fakePush.sent().isEmpty());
        assertEquals(1, fakePush.sent().size());
        assertEquals("kept", fakePush.sent().get(0).push().body());
        assertEquals(String.valueOf(kept), fakePush.sent().get(0).push().data().get("message_id"));
    }

    @Test
    void deletedFrameAndReloadNeverCarryDeletedContent() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long aId = id("a@x.com");
        long bId = id("b@x.com");
        String url = "/files/2026/12/secret-photo.png";
        uploads.save(new Upload(aId, url, "image/png", 67L));
        Client cb = connectAs(b, bId);

        String body = json.writeValueAsString(Map.of("type", "IMAGE", "mediaUrl", url));
        long msgId = restOk("POST", "/api/v1/conversations/" + bId + "/messages", a, body).get("id").asLong();
        assertEquals(url, nextFrame(cb, type("message")).get("message").get("mediaUrl").asString());

        restOk("DELETE", "/api/v1/messages/" + msgId, a, null);

        JsonNode deleted = nextFrame(cb, type("deleted"));
        assertEquals(msgId, deleted.get("messageId").asLong());
        assertTrue(deleted.get("conversationId").asLong() > 0);
        assertFalse(deleted.has("body"));
        assertFalse(deleted.has("mediaUrl"));
        assertFalse(deleted.has("message"));
        assertFalse(deleted.toString().contains("secret-photo"));

        JsonNode history = restOk("GET", "/api/v1/conversations/" + aId + "/messages", b, null);
        JsonNode reloaded = history.get("messages").get(0);
        assertTrue(reloaded.get("deleted").asBoolean());
        assertTrue(reloaded.get("body").isNull());
        assertTrue(reloaded.get("mediaUrl").isNull());
    }

    /** The bulk updates must not leave a stale managed entity behind for after-commit listeners to read. */
    @Test
    void bulkUpdatesClearThePersistenceContext() throws Exception {
        String a = register("a@x.com");
        register("b@x.com");
        long msgId = sendText(a, id("b@x.com"), "secret");
        long convId = messages.findById(msgId).orElseThrow().getConversationId();
        Instant later = Instant.now().plus(1, ChronoUnit.HOURS).truncatedTo(ChronoUnit.MICROS);

        tx.executeWithoutResult(s -> {
            assertFalse(messages.findById(msgId).orElseThrow().isDeleted()); // now managed
            assertEquals(1, messages.markDeleted(msgId, Instant.now()));
            assertTrue(messages.findById(msgId).orElseThrow().isDeleted());

            assertNotEquals(later, conversations.findById(convId).orElseThrow().getLastMessageAt()); // managed
            conversations.touch(convId, later);
            assertEquals(later, conversations.findById(convId).orElseThrow().getLastMessageAt());
        });
    }
}
