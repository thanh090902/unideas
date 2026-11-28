package com.ThanhT.Final_project.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

public record CommentResponse(
        UUID uuid,
        UUID authorUuid,
        String authorName,
        String content,
        LocalDateTime createdAt,
        Boolean isInstructorAuthor,
        Boolean isAdminAuthor,
        ReactionSummaryResponse reactionSummary,
        UUID parentCommentUuid,
        String imageUrl
) {
}
