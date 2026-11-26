package com.example.revise.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;
import lombok.experimental.FieldDefaults;

// Khuon tra ve chung cho MOI endpoint - khong tra entity/DTO tran (xem CLAUDE.md muc 3).
// code mac dinh 1000 danh rieng cho response THANH CONG - ErrorCode thuc su bat dau tu 1001
// nen khong bao gio dung so voi loi thuc (xem ErrorCode.java). traceId chua dung toi, de san
// cho viec trace log phan tan sau nay.
@Data
@AllArgsConstructor
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@FieldDefaults(level = AccessLevel.PRIVATE)
@Builder
public class ApiResponse<T> {
    @Builder.Default
    int code = 1000;
    T result;
    String message;
    String path;
    @Builder.Default
    String traceId = "None";
    long timestamp;
}
