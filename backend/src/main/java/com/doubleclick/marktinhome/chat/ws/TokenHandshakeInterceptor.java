package com.doubleclick.marktinhome.chat.ws;

import com.doubleclick.marktinhome.security.TokenService;
import com.doubleclick.marktinhome.user.User;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Authenticates the handshake: {@code Sec-WebSocket-Protocol: bearer,<token>} (comma separated, trimmed).
 * A missing, unknown, expired or revoked token is answered with HTTP 401 and no socket.
 */
@Component
public class TokenHandshakeInterceptor implements HandshakeInterceptor {

    static final String PROTOCOL = "bearer";

    private final TokenService tokens;

    public TokenHandshakeInterceptor(TokenService tokens) {
        this.tokens = tokens;
    }

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler,
                                   Map<String, Object> attributes) {
        String token = bearerToken(request.getHeaders().get(WebSocketHttpHeaders.SEC_WEBSOCKET_PROTOCOL));
        Optional<User> user = token == null ? Optional.empty() : tokens.authenticate(token);
        if (user.isEmpty()) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
        attributes.put(ChatSocketRegistry.USER_ID, user.get().getId());
        attributes.put(ChatSocketRegistry.TOKEN_HASH, TokenService.hash(token));
        return true;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler,
                               Exception exception) {
    }

    /** The value right after "bearer" in the offered protocols, or null. */
    static String bearerToken(List<String> headerValues) {
        if (headerValues == null) return null;
        List<String> parts = headerValues.stream()
                .flatMap(v -> Arrays.stream(v.split(",")))
                .map(String::trim)
                .filter(p -> !p.isEmpty())
                .toList();
        for (int i = 0; i < parts.size() - 1; i++) {
            if (PROTOCOL.equalsIgnoreCase(parts.get(i))) return parts.get(i + 1);
        }
        return null;
    }
}
