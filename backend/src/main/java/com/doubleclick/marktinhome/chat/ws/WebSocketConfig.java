package com.doubleclick.marktinhome.chat.ws;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final ChatSocketHandler handler;
    private final TokenHandshakeInterceptor auth;

    public WebSocketConfig(ChatSocketHandler handler, TokenHandshakeInterceptor auth) {
        this.handler = handler;
        this.auth = auth;
    }

    /**
     * Any origin: the socket authenticates with a bearer token the client must hold, never with a cookie, so a
     * foreign page gains nothing (and mobile clients send no or arbitrary origins).
     */
    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(handler, "/ws").addInterceptors(auth).setAllowedOriginPatterns("*");
    }
}
