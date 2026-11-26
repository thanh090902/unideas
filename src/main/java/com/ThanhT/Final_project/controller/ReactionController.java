package com.ThanhT.Final_project.controller;

import com.ThanhT.Final_project.dto.ApiResponse;
import com.ThanhT.Final_project.dto.request.ReactionRequest;
import com.ThanhT.Final_project.dto.response.ReactionSummaryResponse;
import com.ThanhT.Final_project.service.interfaces.ReactionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ReactionController {

    ReactionService reactionService;

    // ================= REACT TO POST (upsert) =================
    @PutMapping("/posts/{postUuid}/reactions")
    public ApiResponse<ReactionSummaryResponse> reactToPost(
            @PathVariable UUID postUuid,
            @RequestBody @Valid ReactionRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<ReactionSummaryResponse>builder()
                .result(reactionService.reactToPost(postUuid, request.type()))
                .message("React to post successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= UNREACT TO POST =================
    @DeleteMapping("/posts/{postUuid}/reactions")
    public ApiResponse<Void> unreactToPost(
            @PathVariable UUID postUuid,
            HttpServletRequest http
    ) {
        reactionService.unreactToPost(postUuid);

        return ApiResponse.<Void>builder()
                .message("Remove reaction successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= REACT TO COMMENT (upsert) =================
    @PutMapping("/comments/{commentUuid}/reactions")
    public ApiResponse<ReactionSummaryResponse> reactToComment(
            @PathVariable UUID commentUuid,
            @RequestBody @Valid ReactionRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<ReactionSummaryResponse>builder()
                .result(reactionService.reactToComment(commentUuid, request.type()))
                .message("React to comment successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= UNREACT TO COMMENT =================
    @DeleteMapping("/comments/{commentUuid}/reactions")
    public ApiResponse<Void> unreactToComment(
            @PathVariable UUID commentUuid,
            HttpServletRequest http
    ) {
        reactionService.unreactToComment(commentUuid);

        return ApiResponse.<Void>builder()
                .message("Remove reaction successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }
}
