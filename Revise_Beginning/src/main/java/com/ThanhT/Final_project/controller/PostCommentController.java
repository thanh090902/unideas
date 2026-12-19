package com.ThanhT.Final_project.controller;

import com.ThanhT.Final_project.dto.ApiResponse;
import com.ThanhT.Final_project.dto.request.CommentCreateRequest;
import com.ThanhT.Final_project.dto.response.CommentResponse;
import com.ThanhT.Final_project.service.interfaces.PostCommentService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/posts/{postUuid}/comments")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class PostCommentController {

    PostCommentService postCommentService;

    // ================= CREATE COMMENT =================
    @PostMapping
    public ApiResponse<CommentResponse> create(
            @PathVariable UUID postUuid,
            @RequestBody @Valid CommentCreateRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<CommentResponse>builder()
                .result(postCommentService.create(postUuid, request))
                .message("Create comment successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= LIST COMMENTS =================
    @GetMapping
    public ApiResponse<List<CommentResponse>> list(
            @PathVariable UUID postUuid,
            HttpServletRequest http
    ) {
        return ApiResponse.<List<CommentResponse>>builder()
                .result(postCommentService.list(postUuid))
                .message("Get comments successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }
}
