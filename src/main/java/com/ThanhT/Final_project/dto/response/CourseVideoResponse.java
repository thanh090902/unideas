package com.ThanhT.Final_project.dto.response;

import com.ThanhT.Final_project.enums.UploadStatus;
import com.fasterxml.jackson.annotation.JsonInclude;

// playbackUrl chi duoc dien khi nguoi goi da ghi danh (hoac la chu so huu) va video da READY.
// watchedSeconds/firstPassCompleted/completed/locked chi duoc dien khi nguoi goi la hoc vien co
// Enrollment - frontend dung watchedSeconds/firstPassCompleted de dung thanh tien trinh tuy bien,
// chan tua toi khi chua xem het lan dau; completed=true de frontend hien dau tick MA KHONG CAN
// tinh lai nguong 90% (tranh trung logic voi backend); locked=true nghia la mot video truoc do
// co quiz chua lam (Module 08). Ca 4 field nay bat buoc phai duoc backend "hydrate" (khong chi tin
// state cuc bo tren trinh duyet) de tien do khong bien mat sau khi tai lai trang.
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CourseVideoResponse(
        Long id,
        String title,
        Integer durationSeconds,
        Integer orderIndex,
        UploadStatus uploadStatus,
        String playbackUrl,
        Integer watchedSeconds,
        Boolean firstPassCompleted,
        Boolean completed,
        Boolean locked
) {
}
