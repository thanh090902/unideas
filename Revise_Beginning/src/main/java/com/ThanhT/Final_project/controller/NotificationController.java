package com.ThanhT.Final_project.controller;

import com.ThanhT.Final_project.dto.ApiResponse;
import com.ThanhT.Final_project.dto.response.NotificationResponse;
import com.ThanhT.Final_project.dto.response.UnreadCountResponse;
import com.ThanhT.Final_project.service.interfaces.NotificationService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/notifications")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class NotificationController {

    NotificationService notificationService;

    private static final int LIST_LIMIT = 50;

    // ================= LIST MINE =================
    @GetMapping
    public ApiResponse<List<NotificationResponse>> list(HttpServletRequest http) {
        return ApiResponse.<List<NotificationResponse>>builder()
                .result(notificationService.listMine(LIST_LIMIT))
                .message("Get notifications successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= UNREAD COUNT =================
    @GetMapping("/unread-count")
    public ApiResponse<UnreadCountResponse> unreadCount(HttpServletRequest http) {
        return ApiResponse.<UnreadCountResponse>builder()
                .result(notificationService.unreadCount())
                .message("Get unread notification count successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= MARK ONE READ =================
    @PatchMapping("/{uuid}/read")
    public ApiResponse<Void> markRead(@PathVariable UUID uuid, HttpServletRequest http) {
        notificationService.markRead(uuid);

        return ApiResponse.<Void>builder()
                .message("Mark notification as read successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= MARK ALL READ =================
    @PatchMapping("/read-all")
    public ApiResponse<Void> markAllRead(HttpServletRequest http) {
        notificationService.markAllRead();

        return ApiResponse.<Void>builder()
                .message("Mark all notifications as read successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }
}
