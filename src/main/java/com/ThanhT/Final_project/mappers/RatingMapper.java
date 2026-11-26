package com.ThanhT.Final_project.mappers;

import com.ThanhT.Final_project.dto.response.RatingResponse;
import com.ThanhT.Final_project.entities.course.CourseRatingEntity;
import org.springframework.stereotype.Component;

@Component
public class RatingMapper {

    public RatingResponse toResponse(CourseRatingEntity entity) {
        if (entity == null) return null;

        return new RatingResponse(
                entity.getUuid(),
                entity.getUser().getFullName(),
                entity.getRating(),
                entity.getComment(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
