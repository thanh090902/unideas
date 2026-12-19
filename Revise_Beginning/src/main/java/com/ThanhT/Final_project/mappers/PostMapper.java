package com.ThanhT.Final_project.mappers;

import com.ThanhT.Final_project.dto.response.PostResponse;
import com.ThanhT.Final_project.entities.discussion.CoursePostEntity;
import org.springframework.stereotype.Component;

@Component
public class PostMapper {

    public PostResponse toResponse(CoursePostEntity entity) {
        if (entity == null) return null;

        return new PostResponse(
                entity.getUuid(),
                entity.getCourse().getUuid(),
                entity.getAuthor().getUuid(),
                entity.getAuthor().getFullName(),
                entity.getContent(),
                entity.getStatus(),
                entity.getIsUrgent(),
                entity.getCreatedAt()
        );
    }
}
