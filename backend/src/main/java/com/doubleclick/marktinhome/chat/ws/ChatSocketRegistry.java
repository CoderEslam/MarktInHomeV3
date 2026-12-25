package com.doubleclick.marktinhome.chat.ws;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.adapter.NativeWebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongConsumer;
import java.util.function.Predicate;

/**
 * Open sockets by user. A user may have several (one per device). Every session is wrapped so concurrent sends
 * are safe; a send that fails or overflows closes and drops that session only, and never throws to the caller.
 * <p>
 * Half-open sockets (a phone that vanished without a close) are found by pinging: every socket is pinged each
 * {@code app.ws.ping-interval}, and one that has sent nothing (no pong, no frame) for {@code app.ws.idle-timeout}
 * is closed and dropped, which takes its user OFFLINE. This reads inbound traffic only, because a write to a
 * dead peer keeps succeeding into the TCP send buffer for minutes.
 */
@Component
public class ChatSocketRegistry {

    static final String USER_ID = "userId";
    static final String TOKEN_HASH = "tokenHash";
    /** Tomcat's per-session override of its blocking-send timeout, in milliseconds (a Long). */
    static final String BLOCKING_SEND_TIMEOUT = "org.apache.tomcat.websocket.BLOCKING_SEND_TIMEOUT";
    private static final int SEND_TIME_LIMIT_MS = 10_000;
    private static final int BUFFER_SIZE_LIMIT = 512 * 1024;
    private static final CloseStatus SIGNED_OUT = CloseStatus.POLICY_VIOLATION.withReason("Signed out.");
    private static final CloseStatus NOT_ANSWERING = CloseStatus.SESSION_NOT_RELIABLE.withReason("No answer to ping.");

    private static final Logger log = LoggerFactory.getLogger(ChatSocketRegistry.class);

    /** A registered socket and when it last sent anything (System.nanoTime). */
    private record Socket(WebSocketSession session, AtomicLong lastHeard) {
    }

    /** userId → (session id → socket); a user's entry is removed with their last socket. */
    private final Map<Long, Map<String, Socket>> byUser = new ConcurrentHashMap<>();
    private final ObjectMapper json;
    private final long idleTimeoutNanos;
    private final long sendTimeoutMillis;
    private volatile LongConsumer presenceListener = userId -> { };

    public ChatSocketRegistry(ObjectMapper json, @Value("${app.ws.idle-timeout:PT70S}") Duration idleTimeout,
                              @Value("${app.ws.send-timeout:PT3S}") Duration sendTimeout) {
        this.json = json;
        this.idleTimeoutNanos = idleTimeout.toNanos();
        this.sendTimeoutMillis = sendTimeout.toMillis();
    }

    /** Called with a user id whenever their first socket opened or their last one closed. */
    void onPresenceChange(LongConsumer listener) {
        this.presenceListener = listener;
    }

    void add(long userId, WebSocketSession session) {
        boundBlockingSends(session);
        Socket socket = new Socket(
                new ConcurrentWebSocketSessionDecorator(session, SEND_TIME_LIMIT_MS, BUFFER_SIZE_LIMIT),
                new AtomicLong(System.nanoTime()));
        boolean[] first = {false};
        byUser.compute(userId, (id, sockets) -> {
            if (sockets == null) {
                sockets = new ConcurrentHashMap<>();
                first[0] = true;
            }
            sockets.put(session.getId(), socket);
            return sockets;
        });
        if (first[0]) presenceListener.accept(userId);
    }

    /**
     * Frames and pings go out on one shared thread each, so a stalled client must not hold it for Tomcat's default
     * 20 s blocking-send timeout. Ignored for sessions that aren't backed by a Jakarta WebSocket session.
     */
    private void boundBlockingSends(WebSocketSession session) {
        try {
            if (session instanceof NativeWebSocketSession n) {
                jakarta.websocket.Session nativeSession = n.getNativeSession(jakarta.websocket.Session.class);
                if (nativeSession != null) {
                    nativeSession.getUserProperties().put(BLOCKING_SEND_TIMEOUT, sendTimeoutMillis);
                }
            }
        } catch (RuntimeException e) {
            log.debug("Could not bound the send timeout of a socket: {}", e.getClass().getSimpleName());
        }
    }

    /** Idempotent: removing a session twice (closed by us, then reported closed by the container) is harmless. */
    void remove(long userId, String sessionId) {
        boolean[] last = {false};
        byUser.computeIfPresent(userId, (id, sockets) -> {
            if (sockets.remove(sessionId) != null && sockets.isEmpty()) last[0] = true;
            return sockets.isEmpty() ? null : sockets;
        });
        if (last[0]) presenceListener.accept(userId);
    }

    /** The client sent something (a pong or a frame): it is still there. */
    void heard(long userId, String sessionId) {
        heard(userId, sessionId, System.nanoTime());
    }

    void heard(long userId, String sessionId, long now) {
        Map<String, Socket> sockets = byUser.get(userId);
        Socket s = sockets == null ? null : sockets.get(sessionId);
        if (s != null) s.lastHeard().set(now);
    }

    public boolean isOnline(long userId) {
        Map<String, Socket> sockets = byUser.get(userId);
        return sockets != null && !sockets.isEmpty();
    }

    /** Sends the frame as JSON to every open socket of the user. Never throws. */
    public void sendTo(long userId, Object frame) {
        Map<String, Socket> sockets = byUser.get(userId);
        if (sockets == null || sockets.isEmpty()) return;
        TextMessage message;
        try {
            message = new TextMessage(json.writeValueAsString(frame));
        } catch (RuntimeException e) {
            log.warn("Could not encode a {} frame: {}", frame.getClass().getSimpleName(), e.getClass().getSimpleName());
            return;
        }
        for (Socket s : sockets.values()) {
            try {
                s.session().sendMessage(message);
            } catch (Exception e) {
                // Never the payload: frames carry message text.
                log.warn("Socket send to user {} failed ({}); closing that socket", userId, e.getClass().getSimpleName());
                close(userId, s.session(), CloseStatus.SERVER_ERROR);
            }
        }
    }

    @Scheduled(fixedDelayString = "${app.ws.ping-interval:PT25S}")
    void pingAll() {
        pingAll(System.nanoTime());
    }

    /** Drops sockets silent for longer than the idle timeout, and pings the rest. A failed ping drops that socket. */
    void pingAll(long now) {
        byUser.forEach((userId, sockets) -> {
            for (Socket s : List.copyOf(sockets.values())) {
                if (now - s.lastHeard().get() > idleTimeoutNanos) {
                    log.info("A socket of user {} stopped answering pings; closing it", userId);
                    close(userId, s.session(), NOT_ANSWERING);
                    continue;
                }
                try {
                    s.session().sendMessage(new PingMessage());
                } catch (Exception e) {
                    log.info("Ping to a socket of user {} failed ({}); closing it", userId, e.getClass().getSimpleName());
                    close(userId, s.session(), CloseStatus.SESSION_NOT_RELIABLE);
                }
            }
        });
    }

    /** Closes every socket that signed in with this token (logout on one device). */
    public void closeForTokenHash(String tokenHash) {
        byUser.forEach((userId, sockets) ->
                closeWhere(userId, sockets, s -> tokenHash.equals(s.getAttributes().get(TOKEN_HASH))));
    }

    /** Closes every socket of the user (all their tokens were revoked). */
    public void closeForUser(long userId) {
        Map<String, Socket> sockets = byUser.get(userId);
        if (sockets != null) closeWhere(userId, sockets, s -> true);
    }

    /** Closes one socket because its token is no longer valid. */
    void closeSignedOut(long userId, WebSocketSession session) {
        close(userId, session, SIGNED_OUT);
    }

    private void closeWhere(long userId, Map<String, Socket> sockets, Predicate<WebSocketSession> which) {
        for (Socket s : List.copyOf(sockets.values())) {
            if (which.test(s.session())) close(userId, s.session(), SIGNED_OUT);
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
