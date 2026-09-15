package com.ThanhT.Final_project.mappers;

import com.ThanhT.Final_project.dto.response.UrgencyQueueItemResponse;
import com.ThanhT.Final_project.entities.urgency.UrgencyEscalationEntity;
import org.springframework.stereotype.Component;

@Component
public class UrgencyMapper {

    public UrgencyQueueItemResponse toResponse(UrgencyEscalationEntity entity) {
        if (entity == null) return null;

        var post = entity.getPost();
        return new UrgencyQueueItemResponse(
                entity.getUuid(),
                post.getCourse().getUuid(),
                post.getCourse().getTitle(),
                post.getUuid(),
                post.getContent(),
                post.getAuthor().getFullName(),
                entity.getNotifiedInstructorAt(),
                entity.getSlaMinutes(),
                entity.getAcknowledgedAt(),
                entity.getAcknowledgedBy() != null ? entity.getAcknowledgedBy().getFullName() : null
        );
    }
}
