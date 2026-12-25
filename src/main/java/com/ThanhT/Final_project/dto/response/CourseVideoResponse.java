package com.ThanhT.Final_project.dto.response;

import com.ThanhT.Final_project.enums.UploadStatus;
import com.fasterxml.jackson.annotation.JsonInclude;

// playbackUrl is only filled in when the caller has enrolled (or is the owner) and the video is READY.
// watchedSeconds/firstPassCompleted/completed/locked are only filled in when the caller is a student
// with an Enrollment - the frontend uses watchedSeconds/firstPassCompleted to build a custom progress
// bar and block seeking forward before the first full watch; completed=true lets the frontend show the
// checkmark WITHOUT having to recompute the 90% threshold (avoiding duplicating backend logic);
// locked=true means a previous video has an unfinished quiz (Module 08). All 4 of these fields must be
// "hydrated" by the backend (not just trusted from local browser state) so progress doesn't disappear
// after the page is reloaded.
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
