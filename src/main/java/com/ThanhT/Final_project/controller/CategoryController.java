package com.ThanhT.Final_project.controller;

import com.ThanhT.Final_project.dto.ApiResponse;
import com.ThanhT.Final_project.dto.request.CategoryCreateRequest;
import com.ThanhT.Final_project.dto.request.CategoryUpdateRequest;
import com.ThanhT.Final_project.dto.response.CategoryResponse;
import com.ThanhT.Final_project.service.interfaces.CategoryService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/categories")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CategoryController {

    CategoryService categoryService;

    // ================= LIST =================
    @GetMapping
    public ApiResponse<List<CategoryResponse>> list(HttpServletRequest http) {
        return ApiResponse.<List<CategoryResponse>>builder()
                .result(categoryService.list())
                .message("Get category list successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= CREATE =================
    @PostMapping
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<CategoryResponse> create(
            @RequestBody @Valid CategoryCreateRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<CategoryResponse>builder()
                .result(categoryService.create(request))
                .message("Create category successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= UPDATE =================
    @PatchMapping("/{id}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<CategoryResponse> update(
            @PathVariable Long id,
            @RequestBody @Valid CategoryUpdateRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<CategoryResponse>builder()
                .result(categoryService.update(id, request))
                .message("Update category successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= DELETE =================
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<Void> delete(@PathVariable Long id, HttpServletRequest http) {
        categoryService.delete(id);
        return ApiResponse.<Void>builder()
                .message("Delete category successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }
}
