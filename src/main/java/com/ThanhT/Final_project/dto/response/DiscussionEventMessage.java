package com.ThanhT.Final_project.dto.response;

import java.util.UUID;

// A LIGHTWEIGHT signal pushed over WebSocket (/topic/course.{uuid}.discussion) - it does not carry the
// full post/comment data, it just signals "something changed" so the client calls REST again (keeping
// exactly one place that applies the APPROVED-only display rule, avoiding duplicating that logic in two
// places - see UrgentNotificationListener, which uses this same model for urgent alerts too).
public record DiscussionEventMessage(
        String type,
        UUID postUuid,
        UUID commentUuid
) {
    public static final String POST_CREATED = "POST_CREATED";
    public static final String POST_MODERATED = "POST_MODERATED";
    public static final String COMMENT_CREATED = "COMMENT_CREATED";
}
