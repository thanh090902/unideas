package com.ThanhT.Final_project.controller;

import com.ThanhT.Final_project.dto.ApiResponse;
import com.ThanhT.Final_project.dto.request.CartAddItemRequest;
import com.ThanhT.Final_project.dto.response.CartResponse;
import com.ThanhT.Final_project.service.interfaces.CartService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/cart")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CartController {

    CartService cartService;

    // ================= GET CART =================
    @GetMapping
    @PreAuthorize("hasAuthority('ROLE_STUDENT')")
    public ApiResponse<CartResponse> getCart(HttpServletRequest http) {
        return ApiResponse.<CartResponse>builder()
                .result(cartService.getCart())
                .message("Get cart successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= ADD ITEM =================
    @PostMapping("/items")
    @PreAuthorize("hasAuthority('ROLE_STUDENT')")
    public ApiResponse<CartResponse> addItem(
            @RequestBody @Valid CartAddItemRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<CartResponse>builder()
                .result(cartService.addItem(request))
                .message("Add course to cart successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= REMOVE ITEM =================
    @DeleteMapping("/items/{courseId}")
    @PreAuthorize("hasAuthority('ROLE_STUDENT')")
    public ApiResponse<CartResponse> removeItem(
            @PathVariable UUID courseId,
            HttpServletRequest http
    ) {
        return ApiResponse.<CartResponse>builder()
                .result(cartService.removeItem(courseId))
                .message("Remove course from cart successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }
}
