package com.ThanhT.Final_project.mappers;

import com.ThanhT.Final_project.dto.response.PostResponse;
import com.ThanhT.Final_project.dto.response.ReactionSummaryResponse;
import com.ThanhT.Final_project.entities.discussion.CoursePostEntity;
import com.ThanhT.Final_project.enums.UserRole;
import org.springframework.stereotype.Component;

@Component
public class PostMapper {

    public PostResponse toResponse(CoursePostEntity entity) {
        return toResponse(entity, null, null, 0L);
    }

    public PostResponse toResponse(CoursePostEntity entity, ReactionSummaryResponse reactionSummary) {
        return toResponse(entity, reactionSummary, null, 0L);
    }

    // reactionSummary/imageUrl/commentCount are computed separately at the service level (batch query
    // for the whole list, see ReactionService/CoursePostServiceImpl) - the mapper stays pure, it does
    // not inject a repository or S3Presigner itself (following the existing mapper convention).
    public PostResponse toResponse(
            CoursePostEntity entity,
            ReactionSummaryResponse reactionSummary,
            String imageUrl,
            long commentCount
    ) {
        if (entity == null) return null;

        boolean isInstructorAuthor = entity.getAuthor().getId().equals(entity.getCourse().getInstructor().getId());
        boolean isAdminAuthor = entity.getAuthor().getRole() == UserRole.ADMIN;

        return new PostResponse(
                entity.getUuid(),
                entity.getCourse().getUuid(),
                entity.getAuthor().getUuid(),
                entity.getAuthor().getFullName(),
                entity.getContent(),
                entity.getStatus(),
                entity.getIsUrgent(),
                entity.getCreatedAt(),
                isInstructorAuthor,
                isAdminAuthor,
                reactionSummary,
                imageUrl,
                commentCount
        );
    }
}
