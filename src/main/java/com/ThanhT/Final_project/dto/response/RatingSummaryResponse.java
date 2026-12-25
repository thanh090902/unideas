package com.ThanhT.Final_project.dto.response;

import java.util.Map;

public record RatingSummaryResponse(
        double average,
        long count,
        // key = star count (1..5), value = number of ratings with that star count - used to draw the distribution chart on admin stats.
        Map<Integer, Long> distribution
) {
}
