package com.ThanhT.Final_project.mappers;

import com.ThanhT.Final_project.dto.response.EnrollmentResponse;
import com.ThanhT.Final_project.entities.enrollment.EnrollmentEntity;
import org.springframework.stereotype.Component;

@Component
public class EnrollmentMapper {

    public EnrollmentResponse toResponse(EnrollmentEntity entity) {
        if (entity == null) return null;

        return new EnrollmentResponse(
                entity.getCourse().getUuid(),
                entity.getCourse().getTitle(),
                entity.getEnrolledAt(),
                entity.getProgressPercent(),
                entity.getCompletedAt()
        );
    }
}
