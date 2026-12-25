package com.doubleclick.marktinhome.chat.ws;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongConsumer;
import java.util.function.Predicate;

/**
 * Open sockets by user. A user may have several (one per device). Every session is wrapped so concurrent sends
 * are safe; a send that fails or overflows closes and drops that session only, and never throws to the caller.
 */
@Component
public class ChatSocketRegistry {

    static final String USER_ID = "userId";
    static final String TOKEN_HASH = "tokenHash";
    private static final int SEND_TIME_LIMIT_MS = 10_000;
    private static final int BUFFER_SIZE_LIMIT = 512 * 1024;
    private static final CloseStatus SIGNED_OUT = CloseStatus.POLICY_VIOLATION.withReason("Signed out.");

    private static final Logger log = LoggerFactory.getLogger(ChatSocketRegistry.class);

    /** userId → (session id → decorated session); a user's entry is removed with their last session. */
    private final Map<Long, Map<String, WebSocketSession>> byUser = new ConcurrentHashMap<>();
    private final ObjectMapper json;
    private volatile LongConsumer presenceListener = userId -> { };

    public ChatSocketRegistry(ObjectMapper json) {
        this.json = json;
    }

    /** Called with a user id whenever their first socket opened or their last one closed. */
    void onPresenceChange(LongConsumer listener) {
        this.presenceListener = listener;
    }

    void add(long userId, WebSocketSession session) {
        WebSocketSession safe = new ConcurrentWebSocketSessionDecorator(session, SEND_TIME_LIMIT_MS, BUFFER_SIZE_LIMIT);
        boolean[] first = {false};
        byUser.compute(userId, (id, sessions) -> {
            if (sessions == null) {
                sessions = new ConcurrentHashMap<>();
                first[0] = true;
            }
            sessions.put(session.getId(), safe);
            return sessions;
        });
        if (first[0]) presenceListener.accept(userId);
    }

    /** Idempotent: removing a session twice (closed by us, then reported closed by the container) is harmless. */
    void remove(long userId, String sessionId) {
        boolean[] last = {false};
        byUser.computeIfPresent(userId, (id, sessions) -> {
            if (sessions.remove(sessionId) != null && sessions.isEmpty()) last[0] = true;
            return sessions.isEmpty() ? null : sessions;
        });
        if (last[0]) presenceListener.accept(userId);
    }

    public boolean isOnline(long userId) {
        Map<String, WebSocketSession> sessions = byUser.get(userId);
        return sessions != null && !sessions.isEmpty();
    }

    /** Sends the frame as JSON to every open socket of the user. Never throws. */
    public void sendTo(long userId, Object frame) {
        Map<String, WebSocketSession> sessions = byUser.get(userId);
        if (sessions == null || sessions.isEmpty()) return;
        TextMessage message;
        try {
            message = new TextMessage(json.writeValueAsString(frame));
        } catch (RuntimeException e) {
            log.warn("Could not encode a {} frame: {}", frame.getClass().getSimpleName(), e.getClass().getSimpleName());
            return;
        }
        for (WebSocketSession s : sessions.values()) {
            try {
                s.sendMessage(message);
            } catch (Exception e) {
                // Never the payload: frames carry message text.
                log.warn("Socket send to user {} failed ({}); closing that socket", userId, e.getClass().getSimpleName());
                close(userId, s, CloseStatus.SERVER_ERROR);
            }
        }
    }

    /** Closes every socket that signed in with this token (logout on one device). */
    public void closeForTokenHash(String tokenHash) {
        byUser.forEach((userId, sessions) ->
                closeWhere(userId, sessions, s -> tokenHash.equals(s.getAttributes().get(TOKEN_HASH))));
    }

    /** Closes every socket of the user (all their tokens were revoked). */
    public void closeForUser(long userId) {
        Map<String, WebSocketSession> sessions = byUser.get(userId);
        if (sessions != null) closeWhere(userId, sessions, s -> true);
    }

    private void closeWhere(long userId, Map<String, WebSocketSession> sessions, Predicate<WebSocketSession> which) {
        for (WebSocketSession s : List.copyOf(sessions.values())) {
            if (which.test(s)) close(userId, s, SIGNED_OUT);
        }
    }

    private void close(long userId, WebSocketSession s, CloseStatus status) {
        try {
            s.close(status);
        } catch (Exception e) {
            log.debug("Closing a socket of user {} failed: {}", userId, e.getClass().getSimpleName());
        }
        remove(userId, s.getId());
    }
}
