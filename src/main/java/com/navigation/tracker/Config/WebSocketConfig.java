package com.navigation.tracker.Config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

import com.navigation.tracker.Handler.LocationHandler;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final LocationHandler handler;

    public WebSocketConfig(LocationHandler handler) {
        this.handler = handler;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        // "*" is convenient behind a tunnel while testing; restrict to your domain in
        // production
        registry.addHandler(handler, "/ws").setAllowedOriginPatterns("*");
    }
}
