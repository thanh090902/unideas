package com.ThanhT.Final_project.controller;

import com.ThanhT.Final_project.dto.ApiResponse;
import com.ThanhT.Final_project.dto.response.OrderCheckoutResponse;
import com.ThanhT.Final_project.dto.response.OrderDetailResponse;
import com.ThanhT.Final_project.dto.response.OrderSummaryResponse;
import com.ThanhT.Final_project.dto.response.PageResponse;
import com.ThanhT.Final_project.enums.OrderStatus;
import com.ThanhT.Final_project.service.interfaces.OrderService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class OrderController {

    OrderService orderService;

    // ================= CHECKOUT =================
    @PostMapping("/checkout")
    @PreAuthorize("hasAuthority('ROLE_STUDENT')")
    public ApiResponse<OrderCheckoutResponse> checkout(HttpServletRequest http) {
        return ApiResponse.<OrderCheckoutResponse>builder()
                .result(orderService.checkout())
                .message("Checkout successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= MY ORDERS =================
    @GetMapping("/mine")
    @PreAuthorize("hasAuthority('ROLE_STUDENT')")
    public ApiResponse<PageResponse<OrderSummaryResponse>> mine(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            HttpServletRequest http
    ) {
        return ApiResponse.<PageResponse<OrderSummaryResponse>>builder()
                .result(orderService.myOrders(page, size))
                .message("Get my orders successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // hello word. Testing cicd deployment

    // ================= DETAIL (chu don hoac admin) =================
    @GetMapping("/{id}")
    public ApiResponse<OrderDetailResponse> detail(
            @PathVariable UUID id,
            HttpServletRequest http
    ) {
        return ApiResponse.<OrderDetailResponse>builder()
                .result(orderService.getOrder(id))
                .message("Get order detail successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= ADMIN LIST =================
    @GetMapping
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<PageResponse<OrderSummaryResponse>> adminList(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            HttpServletRequest http
    ) {
        return ApiResponse.<PageResponse<OrderSummaryResponse>>builder()
                .result(orderService.adminList(status, page, size))
                .message("Get all orders successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }
}
