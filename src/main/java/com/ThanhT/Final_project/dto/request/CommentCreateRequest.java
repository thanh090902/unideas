package com.ThanhT.Final_project.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CommentCreateRequest(

        @NotBlank
        @Size(max = 2000)
        String content,

        // null = create a top-level comment. A value = reply to that exact top-level comment (Module 05,
        // one-level reply) - see PostCommentServiceImpl.create() for the acceptance condition.
        UUID parentCommentUuid,

        // S3 key returned from POST /posts/attachments/presign after the client finishes PUTting the image - null = no attachment.
        @Size(max = 500)
        String imageKey
) {
}
