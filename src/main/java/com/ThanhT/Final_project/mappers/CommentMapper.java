package com.ThanhT.Final_project.mappers;

import com.ThanhT.Final_project.dto.response.CommentResponse;
import com.ThanhT.Final_project.dto.response.ReactionSummaryResponse;
import com.ThanhT.Final_project.entities.discussion.PostCommentEntity;
import com.ThanhT.Final_project.enums.UserRole;
import org.springframework.stereotype.Component;

@Component
public class CommentMapper {

    public CommentResponse toResponse(PostCommentEntity entity) {
        return toResponse(entity, null, null);
    }

    public CommentResponse toResponse(PostCommentEntity entity, ReactionSummaryResponse reactionSummary) {
        return toResponse(entity, reactionSummary, null);
    }

    public CommentResponse toResponse(PostCommentEntity entity, ReactionSummaryResponse reactionSummary, String imageUrl) {
        if (entity == null) return null;

        boolean isInstructorAuthor = entity.getAuthor().getId()
                .equals(entity.getPost().getCourse().getInstructor().getId());
        boolean isAdminAuthor = entity.getAuthor().getRole() == UserRole.ADMIN;

        return new CommentResponse(
                entity.getUuid(),
                entity.getAuthor().getUuid(),
                entity.getAuthor().getFullName(),
                entity.getContent(),
                entity.getCreatedAt(),
                isInstructorAuthor,
                isAdminAuthor,
                reactionSummary,
                entity.getParentComment() == null ? null : entity.getParentComment().getUuid(),
                imageUrl
        );
    }
}
