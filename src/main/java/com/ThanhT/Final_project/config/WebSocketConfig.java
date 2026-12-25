package com.ThanhT.Final_project.config;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import java.util.Arrays;

// Plain STOMP (no SockJS) over /ws, using Spring's internal SimpleBroker (no need for the Amazon MQ
// STOMP plugin while still running locally - see CLAUDE.md, this is the lower-infrastructure-risk
// choice compared to relaying through an external broker, while still being real WebSocket/STOMP
// per spec). Instructors subscribe to /topic/instructor.{instructorUuid}.urgent - see
// StompAuthChannelInterceptor for the authentication part.
@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final StompAuthChannelInterceptor stompAuthChannelInterceptor;

    // Same domain list as regular HTTP CORS (see SecurityConfig.corsAllowedOrigins) - comma-separated
    // for multiple domains, used when the frontend is deployed on Vercel (production) differently
    // from dev localhost.
    @Value("${app.cors.allowed-origins}")
    private String allowedOrigins;

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns(Arrays.stream(allowedOrigins.split(",")).map(String::trim).toArray(String[]::new));
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic");
        registry.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(stompAuthChannelInterceptor);
    }
}
