package com.ThanhT.Final_project.dto.response;

import com.ThanhT.Final_project.enums.ReactionType;

import java.util.Map;

public record ReactionSummaryResponse(
        long totalCount,
        Map<ReactionType, Long> countsByType,
        ReactionType myReaction
) {
}
