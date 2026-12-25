package com.ThanhT.Final_project.mappers;

import com.ThanhT.Final_project.dto.response.CourseVideoResponse;
import com.ThanhT.Final_project.entities.course.CourseVideoEntity;
import com.ThanhT.Final_project.entities.enrollment.VideoProgressEntity;
import org.springframework.stereotype.Component;

@Component
public class CourseVideoMapper {

    public CourseVideoResponse toResponse(CourseVideoEntity entity, String playbackUrl) {
        return toResponse(entity, playbackUrl, null, null);
    }

    public CourseVideoResponse toResponse(CourseVideoEntity entity, String playbackUrl, VideoProgressEntity progress) {
        return toResponse(entity, playbackUrl, progress, null);
    }

    public CourseVideoResponse toResponse(CourseVideoEntity entity, String playbackUrl, VideoProgressEntity progress, Boolean locked) {
        if (entity == null) return null;

        return new CourseVideoResponse(
                entity.getId(),
                entity.getTitle(),
                entity.getDurationSeconds(),
                entity.getOrderIndex(),
                entity.getUploadStatus(),
                locked != null && locked ? null : playbackUrl,
                progress != null ? progress.getWatchedSeconds() : null,
                progress != null ? progress.getFirstPassCompleted() : null,
                progress != null ? progress.getCompleted() : null,
                locked
        );
    }
}
