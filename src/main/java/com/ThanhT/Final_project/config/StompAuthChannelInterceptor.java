package com.ThanhT.Final_project.config;

import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.repositories.auth.UserRepository;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// WebSocket uses its own JWT handling (not the regular HTTP filter chain - STOMP CONNECT/SUBSCRIBE
// never goes through JwtAuthFilter). CONNECT: authenticate the token from the "Authorization"
// header exactly like HTTP, set the Authentication as the session's Principal. SUBSCRIBE to the
// urgent-alert topic: only allow the owning instructor (by UUID in the topic) or ADMIN -
// preventing instructor A from eavesdropping on instructor B's alerts just by guessing the UUID.
@Component
@RequiredArgsConstructor
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    private static final Pattern URGENT_TOPIC_PATTERN = Pattern.compile("^/topic/instructor\\.([0-9a-fA-F-]{36})\\.urgent$");
    private static final Pattern COURSE_DISCUSSION_TOPIC_PATTERN = Pattern.compile("^/topic/course\\.([0-9a-fA-F-]{36})\\.discussion$");
    private static final Pattern USER_NOTIFICATIONS_TOPIC_PATTERN = Pattern.compile("^/topic/user\\.([0-9a-fA-F-]{36})\\.notifications$");

    private final JwtService jwtService;
    private final UserRepository userRepository;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {

        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) return message;

        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            handleConnect(accessor);
        } else if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            handleSubscribe(accessor);
        }

        return message;
    }

    private void handleConnect(StompHeaderAccessor accessor) {

        String header = accessor.getFirstNativeHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw new org.springframework.messaging.MessagingException("Missing bearer token");
        }

        String token = header.substring(7);

        try {
            Claims claims = jwtService.extractAllClaims(token);
            String username = claims.getSubject();
            String role = claims.get("role", String.class);

            List<GrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
            accessor.setUser(new UsernamePasswordAuthenticationToken(username, null, authorities));
        } catch (Exception e) {
            throw new org.springframework.messaging.MessagingException("Invalid token", e);
        }
    }

    private void handleSubscribe(StompHeaderAccessor accessor) {

        String destination = accessor.getDestination();
        if (destination == null) return;

        Matcher urgentMatcher = URGENT_TOPIC_PATTERN.matcher(destination);
        if (urgentMatcher.matches()) {
            handleUrgentTopicSubscribe(accessor, urgentMatcher.group(1));
            return;
        }

        Matcher discussionMatcher = COURSE_DISCUSSION_TOPIC_PATTERN.matcher(destination);
        if (discussionMatcher.matches()) {
            handleDiscussionTopicSubscribe(accessor, discussionMatcher.group(1));
            return;
        }

        Matcher notificationsMatcher = USER_NOTIFICATIONS_TOPIC_PATTERN.matcher(destination);
        if (notificationsMatcher.matches()) {
            handleUserNotificationsTopicSubscribe(accessor, notificationsMatcher.group(1));
            return;
        }

        // other topics - no rule applied here
    }

    private void handleUrgentTopicSubscribe(StompHeaderAccessor accessor, String instructorUuid) {
        UserEntity currentUser = requireAuthenticatedUser(accessor);

        boolean allowed = currentUser.getRole() == UserRole.ADMIN
                || currentUser.getUuid().toString().equals(instructorUuid);

        if (!allowed) {
            throw new org.springframework.messaging.MessagingException("Not allowed to subscribe to this topic");
        }
    }

    // Discussion is an open community for the whole course - anyone logged in can listen (already
    // authenticated in handleConnect), no longer restricted by enrollment/course ownership like before.
    private void handleDiscussionTopicSubscribe(StompHeaderAccessor accessor, String courseUuid) {
        requireAuthenticatedUser(accessor);
    }

    // Personal notifications - only the owner (by UUID in the topic) or ADMIN can listen,
    // preventing user A from guessing user B's UUID to eavesdrop on someone else's notifications.
    private void handleUserNotificationsTopicSubscribe(StompHeaderAccessor accessor, String userUuid) {
        UserEntity currentUser = requireAuthenticatedUser(accessor);

        boolean allowed = currentUser.getRole() == UserRole.ADMIN
                || currentUser.getUuid().toString().equals(userUuid);

        if (!allowed) {
            throw new org.springframework.messaging.MessagingException("Not allowed to subscribe to this topic");
        }
    }

    private UserEntity requireAuthenticatedUser(StompHeaderAccessor accessor) {
        if (accessor.getUser() == null) {
            throw new org.springframework.messaging.MessagingException("Unauthenticated subscribe");
        }

        String username = accessor.getUser().getName();
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new org.springframework.messaging.MessagingException("Unauthenticated subscribe"));
    }
}
