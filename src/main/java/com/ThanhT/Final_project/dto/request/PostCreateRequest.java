package com.ThanhT.Final_project.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PostCreateRequest(

        @NotBlank
        @Size(max = 5000)
        String content,

        // Key S3 tra ve tu POST /posts/attachments/presign sau khi client da PUT xong anh - null = khong dinh kem.
        @Size(max = 500)
        String imageKey
) {
}
