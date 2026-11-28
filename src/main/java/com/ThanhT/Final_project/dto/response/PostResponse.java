package com.ThanhT.Final_project.dto.response;

import com.ThanhT.Final_project.enums.PostStatus;

import java.time.LocalDateTime;
import java.util.UUID;

public record PostResponse(
        UUID uuid,
        UUID courseUuid,
        UUID authorUuid,
        String authorName,
        String content,
        PostStatus status,
        Boolean isUrgent,
        LocalDateTime createdAt,
        Boolean isInstructorAuthor,
        Boolean isAdminAuthor,
        ReactionSummaryResponse reactionSummary,
        String imageUrl,
        long commentCount
) {
}
