package com.ThanhT.Final_project.dto.response;

import com.ThanhT.Final_project.enums.UploadStatus;
import com.fasterxml.jackson.annotation.JsonInclude;

// playbackUrl chi duoc dien khi nguoi goi da ghi danh (hoac la chu so huu) va video da READY.
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CourseVideoResponse(
        Long id,
        String title,
        Integer durationSeconds,
        Integer orderIndex,
        UploadStatus uploadStatus,
        String playbackUrl
) {
}
