package com.doubleclick.marktinhome.chat.ws;

import com.doubleclick.marktinhome.security.TokenService;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.adapter.NativeWebSocketSession;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** The silent-socket sweep, a failed ping, and the token re-check after registering; no container needed. */
class SocketLifecycleTest {

    private static final long SECOND = 1_000_000_000L;

    private final List<Long> presenceChanges = new ArrayList<>();
    private final ChatSocketRegistry registry =
            new ChatSocketRegistry(JsonMapper.shared(), Duration.ofSeconds(3), Duration.ofMillis(2500));

    SocketLifecycleTest() {
        registry.onPresenceChange(presenceChanges::add);
    }

    private static WebSocketSession session(String id, long userId) {
        WebSocketSession s = mock(WebSocketSession.class);
        Map<String, Object> attributes = new HashMap<>();
        attributes.put(ChatSocketRegistry.USER_ID, userId);
        attributes.put(ChatSocketRegistry.TOKEN_HASH, "hash-" + id);
        when(s.getId()).thenReturn(id);
        when(s.getAttributes()).thenReturn(attributes);
        when(s.isOpen()).thenReturn(true);
        return s;
    }

    @Test
    void answeringSocketIsPingedAndKept() throws Exception {
        WebSocketSession s = session("s1", 7);
        registry.add(7, s);
        long t0 = System.nanoTime();

        registry.pingAll(t0 + SECOND);
        registry.heard(7, "s1", t0 + 2 * SECOND); // the pong
        registry.pingAll(t0 + 4 * SECOND); // 4 s since connect, but only 2 s since the pong

        verify(s, times(2)).sendMessage(any(PingMessage.class));
        verify(s, never()).close(any(CloseStatus.class));
        assertTrue(registry.isOnline(7));
    }

    @Test
    void silentSocketIsClosedAndDroppedAndUserGoesOffline() throws Exception {
        WebSocketSession silent = session("s1", 7);
        WebSocketSession other = session("s2", 8);
        registry.add(7, silent);
        registry.add(8, other);
        long t0 = System.nanoTime();
        registry.pingAll(t0 + SECOND); // pinged, never answers
        registry.heard(8, "s2", t0 + 3 * SECOND);

        registry.pingAll(t0 + 4 * SECOND);

        verify(silent).close(any(CloseStatus.class));
        assertFalse(registry.isOnline(7));
        assertTrue(registry.isOnline(8));
        assertEquals(List.of(7L, 8L, 7L), presenceChanges); // online, online, then 7 offline
    }

    @Test
    void failedPingClosesAndDropsThatSocketOnly() throws Exception {
        WebSocketSession broken = session("s1", 7);
        WebSocketSession fine = session("s2", 7);
        doThrow(new IOException("broken pipe")).when(broken).sendMessage(any(WebSocketMessage.class));
        registry.add(7, broken);
        registry.add(7, fine);

        registry.pingAll(System.nanoTime());

        verify(broken).close(any(CloseStatus.class));
        verify(fine, never()).close(any(CloseStatus.class));
        assertTrue(registry.isOnline(7)); // still has a socket
        assertEquals(List.of(7L), presenceChanges); // no offline change
    }

    @Test
    void registeringBoundsTomcatBlockingSendTimeout() {
        NativeWebSocketSession s = mock(NativeWebSocketSession.class);
        jakarta.websocket.Session nativeSession = mock(jakarta.websocket.Session.class);
        Map<String, Object> userProperties = new HashMap<>();
        when(s.getId()).thenReturn("s1");
        when(s.getNativeSession(jakarta.websocket.Session.class)).thenReturn(nativeSession);
        when(nativeSession.getUserProperties()).thenReturn(userProperties);

        registry.add(7, s);

        assertEquals(2500L, userProperties.get("org.apache.tomcat.websocket.BLOCKING_SEND_TIMEOUT"));
    }

    @Test
    void registeringANonTomcatSessionStillWorks() {
        WebSocketSession plain = session("s1", 7); // not a NativeWebSocketSession
        NativeWebSocketSession noNative = mock(NativeWebSocketSession.class);
        when(noNative.getId()).thenReturn("s2");

        registry.add(7, plain);
        registry.add(8, noNative);

        assertTrue(registry.isOnline(7));
        assertTrue(registry.isOnline(8));
    }

    @Test
    void socketWhoseTokenWasRevokedMeanwhileIsClosedRightAfterRegistering() throws Exception {
        TokenService tokens = mock(TokenService.class);
        when(tokens.isActiveHash("hash-s1")).thenReturn(false);
        when(tokens.isActiveHash("hash-s2")).thenReturn(true);
        ChatSocketHandler handler = new ChatSocketHandler(registry, null, null, tokens);
        WebSocketSession revoked = session("s1", 7);
        WebSocketSession active = session("s2", 8);

        handler.afterConnectionEstablished(revoked);
        handler.afterConnectionEstablished(active);

        verify(revoked).close(any(CloseStatus.class));
        assertFalse(registry.isOnline(7));
        verify(active, never()).close(any(CloseStatus.class));
        assertTrue(registry.isOnline(8));
    }
}
