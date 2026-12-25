package com.doubleclick.marktinhome.chat.ws;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TypingThrottleTest {

    private static final long SECOND = 1_000_000_000L;

    @Test
    void oncePerTwoSecondsPerPair() {
        ChatSocketHandler h = new ChatSocketHandler(null, null, null, null);
        long t0 = System.nanoTime();
        assertTrue(h.allowTyping(1, 2, t0));
        assertFalse(h.allowTyping(1, 2, t0 + SECOND));
        assertTrue(h.allowTyping(1, 3, t0 + SECOND)); // another pair
        assertTrue(h.allowTyping(2, 1, t0 + SECOND)); // the other direction
        assertTrue(h.allowTyping(1, 2, t0 + 2 * SECOND));
    }

    @Test
    void staleEntriesAreSwept() {
        ChatSocketHandler h = new ChatSocketHandler(null, null, null, null);
        long t0 = System.nanoTime();
        for (int to = 2; to < 1002; to++) h.allowTyping(1, to, t0);
        assertEquals(1000, h.typingEntries());
        h.allowTyping(5, 6, t0 + 3 * SECOND);
        assertEquals(1, h.typingEntries());
    }

    @Test
    void bearerTokenFollowsTheProtocolName() {
        assertEquals("tok", TokenHandshakeInterceptor.bearerToken(List.of("bearer, tok")));
        assertEquals("tok", TokenHandshakeInterceptor.bearerToken(List.of("bearer", "tok")));
        assertEquals("tok", TokenHandshakeInterceptor.bearerToken(List.of(" Bearer ,tok ")));
        assertNull(TokenHandshakeInterceptor.bearerToken(List.of("bearer")));
        assertNull(TokenHandshakeInterceptor.bearerToken(List.of("tok")));
        assertNull(TokenHandshakeInterceptor.bearerToken(null));
    }
}
