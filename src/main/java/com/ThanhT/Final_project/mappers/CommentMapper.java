package com.ThanhT.Final_project.mappers;

import com.ThanhT.Final_project.dto.response.CommentResponse;
import com.ThanhT.Final_project.entities.discussion.PostCommentEntity;
import org.springframework.stereotype.Component;

@Component
public class CommentMapper {

    public CommentResponse toResponse(PostCommentEntity entity) {
        if (entity == null) return null;

        return new CommentResponse(
                entity.getUuid(),
                entity.getAuthor().getUuid(),
                entity.getAuthor().getFullName(),
                entity.getContent(),
                entity.getCreatedAt()
        );
    }
}
