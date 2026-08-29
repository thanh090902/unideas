package com.ThanhT.Final_project.mappers;

import com.ThanhT.Final_project.dto.response.CourseDetailResponse;
import com.ThanhT.Final_project.dto.response.CourseSummaryResponse;
import com.ThanhT.Final_project.dto.response.CourseVideoResponse;
import com.ThanhT.Final_project.entities.course.CategoryEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class CourseMapper {

    public CourseSummaryResponse toSummary(CourseEntity entity) {
        if (entity == null) return null;

        return new CourseSummaryResponse(
                entity.getUuid(),
                entity.getTitle(),
                entity.getSlug(),
                entity.getThumbnailUrl(),
                categoryName(entity),
                entity.getInstructor().getUuid(),
                entity.getInstructor().getFullName(),
                entity.getStatus(),
                entity.getPrice(),
                entity.getCurrency(),
                entity.getIsFree()
        );
    }

    public CourseDetailResponse toDetail(CourseEntity entity, List<CourseVideoResponse> videos) {
        if (entity == null) return null;

        return new CourseDetailResponse(
                entity.getUuid(),
                entity.getTitle(),
                entity.getSlug(),
                entity.getDescription(),
                entity.getThumbnailUrl(),
                categoryName(entity),
                entity.getInstructor().getUuid(),
                entity.getInstructor().getFullName(),
                entity.getStatus(),
                entity.getPrice(),
                entity.getCurrency(),
                entity.getIsFree(),
                entity.getCompletionThresholdPercent(),
                videos,
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    private String categoryName(CourseEntity entity) {
        CategoryEntity category = entity.getCategory();
        return category != null ? category.getName() : null;
    }
}
