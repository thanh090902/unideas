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

// STOMP thuan (khong SockJS) qua /ws, dung SimpleBroker noi bo cua Spring (khong can Amazon MQ
// STOMP plugin luc con chay local - xem CLAUDE.md, day la lua chon dung it rui ro ha tang hon so
// voi relay qua broker ngoai, van la WebSocket/STOMP that theo dung dac ta). Giang vien subscribe
// /topic/instructor.{instructorUuid}.urgent - xem StompAuthChannelInterceptor cho phan xac thuc.
@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final StompAuthChannelInterceptor stompAuthChannelInterceptor;

    // Cung danh sach domain voi CORS HTTP thuong (xem SecurityConfig.corsAllowedOrigins) - phan
    // phay tach nhieu domain, dung khi frontend deploy Vercel (production) khac voi dev localhost.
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
