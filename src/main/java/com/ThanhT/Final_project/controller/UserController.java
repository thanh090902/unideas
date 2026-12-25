package com.ThanhT.Final_project.controller;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.ApiResponse;
import com.ThanhT.Final_project.dto.request.ProfileUpdateRequest;
import com.ThanhT.Final_project.dto.request.UserCreateRequest;
import com.ThanhT.Final_project.dto.request.UserUpdateRequest;
import com.ThanhT.Final_project.dto.response.PageResponse;
import com.ThanhT.Final_project.dto.response.UserResponse;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.service.interfaces.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UserController {

    UserService userService;
    CurrentUserProvider currentUserProvider;

    // ================= LIST =================
    @GetMapping
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<PageResponse<UserResponse>> list(
            @RequestParam(required = false) UserRole role,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            HttpServletRequest http
    ) {
        return ApiResponse.<PageResponse<UserResponse>>builder()
                .result(userService.list(role, page, size))
                .message("Get user list successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= CREATE (Instructor/Admin) =================
    @PostMapping
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<UserResponse> create(
            @RequestBody @Valid UserCreateRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<UserResponse>builder()
                .result(userService.create(request))
                .message("Create user successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= UPDATE (Instructor/Admin) =================
    @PatchMapping("/{uuid}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<UserResponse> update(
            @PathVariable UUID uuid,
            @RequestBody @Valid UserUpdateRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<UserResponse>builder()
                .result(userService.update(uuid, request))
                .message("Update user successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= UPDATE OWN PROFILE (student/instructor/admin editing their own profile) =================
    @PatchMapping("/me")
    public ApiResponse<UserResponse> updateOwnProfile(
            @RequestBody @Valid ProfileUpdateRequest request,
            HttpServletRequest http
    ) {
        UUID currentUuid = currentUserProvider.getCurrentUser().getUuid();
        return ApiResponse.<UserResponse>builder()
                .result(userService.updateOwnProfile(currentUuid, request))
                .message("Update profile successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= SUSPEND =================
    @PatchMapping("/{uuid}/suspend")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<UserResponse> suspend(@PathVariable UUID uuid, HttpServletRequest http) {
        return ApiResponse.<UserResponse>builder()
                .result(userService.setSuspended(uuid, true))
                .message("User suspended successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= UNSUSPEND =================
    @PatchMapping("/{uuid}/unsuspend")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<UserResponse> unsuspend(@PathVariable UUID uuid, HttpServletRequest http) {
        return ApiResponse.<UserResponse>builder()
                .result(userService.setSuspended(uuid, false))
                .message("User unsuspended successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= LIST INSTRUCTORS (public) =================
    @GetMapping("/instructors")
    public ApiResponse<List<UserResponse>> instructors(HttpServletRequest http) {
        return ApiResponse.<List<UserResponse>>builder()
                .result(userService.listInstructors())
                .message("Get instructor list successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }
}
