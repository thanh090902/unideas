package com.ThanhT.Final_project.mappers;

import com.ThanhT.Final_project.dto.response.CourseVideoResponse;
import com.ThanhT.Final_project.entities.course.CourseVideoEntity;
import org.springframework.stereotype.Component;

@Component
public class CourseVideoMapper {

    public CourseVideoResponse toResponse(CourseVideoEntity entity, String playbackUrl) {
        if (entity == null) return null;

        return new CourseVideoResponse(
                entity.getId(),
                entity.getTitle(),
                entity.getDurationSeconds(),
                entity.getOrderIndex(),
                entity.getUploadStatus(),
                playbackUrl
        );
    }
}
