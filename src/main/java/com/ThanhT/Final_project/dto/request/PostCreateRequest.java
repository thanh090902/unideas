package com.ThanhT.Final_project.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PostCreateRequest(

        @NotBlank
        @Size(max = 5000)
        String content,

        // S3 key returned from POST /posts/attachments/presign after the client finishes PUTting the image - null = no attachment.
        @Size(max = 500)
        String imageKey
) {
}
