package com.mountblue.redditclone.configuration;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.*;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        // Messages from server to client will be prefixed with /topic
        config.enableSimpleBroker("/topic", "/queue");
        // Messages from client to server will be prefixed with /app
        config.setApplicationDestinationPrefixes("/app");
        // For private/direct messages
        config.setUserDestinationPrefix("/user");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // The endpoint clients connect to, with SockJS fallback
        registry.addEndpoint("/ws").withSockJS();
    }
}