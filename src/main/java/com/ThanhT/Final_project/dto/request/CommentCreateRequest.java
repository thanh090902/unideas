package com.ThanhT.Final_project.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CommentCreateRequest(

        @NotBlank
        @Size(max = 2000)
        String content,

        // null = tao comment top-level. Co gia tri = reply vao dung comment top-level nay (Module 05,
        // reply 1 cap) - xem PostCommentServiceImpl.create() de biet dieu kien chap nhan.
        UUID parentCommentUuid,

        // Key S3 tra ve tu POST /posts/attachments/presign sau khi client da PUT xong anh - null = khong dinh kem.
        @Size(max = 500)
        String imageKey
) {
}
