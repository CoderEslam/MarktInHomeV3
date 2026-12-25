package com.doubleclick.marktinhome.chat.ws;

import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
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

    /**
     * After-commit frame work runs here, off the request thread, so a request never waits on a socket or holds a
     * second connection. One thread keeps frames in event order; when the queue is full a frame is dropped
     * (the app re-syncs over REST), never the request.
     */
    @Bean(name = "socketExecutor")
    public ThreadPoolTaskExecutor socketExecutor() {
        ThreadPoolTaskExecutor ex = new ThreadPoolTaskExecutor();
        ex.setCorePoolSize(1);
        ex.setMaxPoolSize(1);
        ex.setQueueCapacity(10_000);
        ex.setThreadNamePrefix("socket-");
        ex.setRejectedExecutionHandler((task, executor) ->
                LoggerFactory.getLogger(WebSocketConfig.class).warn("Socket queue full; dropping a frame task"));
        return ex;
    }
}
