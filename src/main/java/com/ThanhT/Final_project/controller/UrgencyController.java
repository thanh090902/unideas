package com.ThanhT.Final_project.controller;

import com.ThanhT.Final_project.dto.ApiResponse;
import com.ThanhT.Final_project.dto.response.UrgencyQueueItemResponse;
import com.ThanhT.Final_project.service.interfaces.UrgencyService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/urgency")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@PreAuthorize("hasAnyAuthority('ROLE_INSTRUCTOR', 'ROLE_ADMIN')")
public class UrgencyController {

    UrgencyService urgencyService;

    // ================= QUEUE =================
    @GetMapping
    public ApiResponse<List<UrgencyQueueItemResponse>> queue(
            @RequestParam(defaultValue = "false") boolean onlyPending,
            HttpServletRequest http
    ) {
        return ApiResponse.<List<UrgencyQueueItemResponse>>builder()
                .result(urgencyService.listQueue(onlyPending))
                .message("Get urgency queue successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= ACKNOWLEDGE (stop the SLA clock) =================
    @PatchMapping("/{id}/acknowledge")
    public ApiResponse<UrgencyQueueItemResponse> acknowledge(
            @PathVariable UUID id,
            HttpServletRequest http
    ) {
        return ApiResponse.<UrgencyQueueItemResponse>builder()
                .result(urgencyService.acknowledge(id))
                .message("Acknowledge alert successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }
}
