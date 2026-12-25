package com.doubleclick.marktinhome.chat.ws;

import com.doubleclick.marktinhome.chat.ChatService;
import com.doubleclick.marktinhome.security.TokenService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PongMessage;
import org.springframework.web.socket.SubProtocolCapable;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * The socket carries server → client events. From the client it accepts only {@code typing} and {@code read};
 * anything unparsable or unknown is ignored and the socket stays open.
 */
@Component
public class ChatSocketHandler extends TextWebSocketHandler implements SubProtocolCapable {

    static final int TEXT_MESSAGE_SIZE_LIMIT = 8 * 1024;
    private static final long TYPING_INTERVAL_NANOS = TimeUnit.SECONDS.toNanos(2);

    private static final Logger log = LoggerFactory.getLogger(ChatSocketHandler.class);

    public record TypingFrame(String type, long fromUserId) {
    }

    private record Pair(long from, long to) {
    }

    private final ChatSocketRegistry registry;
    private final ChatService chat;
    private final ObjectMapper json;
    private final TokenService tokens;
    /** Last forwarded typing per (from, to); entries older than the interval are swept, so it stays small. */
    private final Map<Pair, Long> lastTyping = new ConcurrentHashMap<>();
    private final AtomicLong lastSweep = new AtomicLong(System.nanoTime());

    public ChatSocketHandler(ChatSocketRegistry registry, ChatService chat, ObjectMapper json, TokenService tokens) {
        this.registry = registry;
        this.chat = chat;
        this.json = json;
        this.tokens = tokens;
    }

    @Override
    public List<String> getSubProtocols() {
        return List.of(TokenHandshakeInterceptor.PROTOCOL);
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        session.setTextMessageSizeLimit(TEXT_MESSAGE_SIZE_LIMIT);
        long userId = userId(session);
        registry.add(userId, session);
        // A logout that committed between the handshake and add() swept the registry before this socket was in it.
        if (!tokens.isActiveHash((String) session.getAttributes().get(ChatSocketRegistry.TOKEN_HASH))) {
            registry.closeSignedOut(userId, session);
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        registry.remove(userId(session), session.getId());
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.debug("Socket transport error for user {}: {}", userId(session), exception.getClass().getSimpleName());
    }

    @Override
    protected void handlePongMessage(WebSocketSession session, PongMessage message) {
        registry.heard(userId(session), session.getId());
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        long me = userId(session);
        registry.heard(me, session.getId());
        JsonNode frame;
        try {
            frame = json.readTree(message.getPayload());
        } catch (RuntimeException e) {
            log.debug("Ignored an unparsable frame from user {}", me);
            return;
        }
        if (frame == null || !frame.isObject()) return;
        switch (frame.path("type").asString("")) {
            case "typing" -> typing(me, frame);
            case "read" -> read(me, frame);
            default -> log.debug("Ignored an unknown frame from user {}", me);
        }
    }

    private void typing(long me, JsonNode frame) {
        Long to = id(frame, "toUserId");
        if (to == null || to == me) return;
        if (allowTyping(me, to, System.nanoTime())) {
            registry.sendTo(to, new TypingFrame("typing", me));
        }
    }

    /** Same effect as POST /conversations/{userId}/read; a refused read is ignored. */
    private void read(long me, JsonNode frame) {
        Long other = id(frame, "userId");
        Long lastMessageId = id(frame, "lastMessageId");
        if (other == null || lastMessageId == null) return;
        try {
            chat.read(me, other, lastMessageId);
        } catch (RuntimeException e) {
            log.debug("Ignored a read frame from user {}: {}", me, e.getClass().getSimpleName());
        }
    }

    /** At most one typing per (from, to) per interval. */
    boolean allowTyping(long from, long to, long now) {
        sweep(now);
        boolean[] allowed = {false};
        lastTyping.compute(new Pair(from, to), (key, last) -> {
            if (last == null || now - last >= TYPING_INTERVAL_NANOS) {
                allowed[0] = true;
                return now;
            }
            return last;
        });
        return allowed[0];
    }

    /** At most once per interval, drops entries that can no longer throttle anything. */
    private void sweep(long now) {
        long previous = lastSweep.get();
        if (now - previous >= TYPING_INTERVAL_NANOS && lastSweep.compareAndSet(previous, now)) {
            lastTyping.values().removeIf(last -> now - last >= TYPING_INTERVAL_NANOS);
        }
    }

    int typingEntries() {
        return lastTyping.size();
    }

    private static Long id(JsonNode frame, String field) {
        JsonNode v = frame.get(field);
        return v != null && v.isIntegralNumber() && v.canConvertToLong() && v.asLong() > 0 ? v.asLong() : null;
    }

    private static long userId(WebSocketSession session) {
        return (Long) session.getAttributes().get(ChatSocketRegistry.USER_ID);
    }
}
