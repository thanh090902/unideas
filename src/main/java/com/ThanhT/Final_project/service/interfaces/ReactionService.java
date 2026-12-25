package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.response.ReactionSummaryResponse;
import com.ThanhT.Final_project.enums.ReactionType;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface ReactionService {

    ReactionSummaryResponse reactToPost(UUID postUuid, ReactionType type);

    void unreactToPost(UUID postUuid);

    ReactionSummaryResponse reactToComment(UUID commentUuid, ReactionType type);

    void unreactToComment(UUID commentUuid);

    // Batch (1 query for the entire post/comment list) so CoursePostServiceImpl.list()/PostCommentServiceImpl.list()
    // doesn't hit N+1 when attaching reactionSummary to each row.
    Map<Long, ReactionSummaryResponse> summarizeForPosts(List<Long> postIds);

    Map<Long, ReactionSummaryResponse> summarizeForComments(List<Long> commentIds);
}
