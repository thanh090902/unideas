package com.ThanhT.Final_project.dto.response;

import java.util.Map;

public record RatingSummaryResponse(
        double average,
        long count,
        // key = so sao (1..5), value = so luong rating co so sao do - dung ve bieu do phan bo tren admin stats.
        Map<Integer, Long> distribution
) {
}
