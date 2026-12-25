package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.request.AttachmentPresignRequest;
import com.ThanhT.Final_project.dto.request.PostCreateRequest;
import com.ThanhT.Final_project.dto.request.PostModerateRequest;
import com.ThanhT.Final_project.dto.response.AttachmentPresignResponse;
import com.ThanhT.Final_project.dto.response.PostResponse;

import java.util.List;
import java.util.UUID;

public interface CoursePostService {

    PostResponse create(UUID courseUuid, PostCreateRequest request);

    List<PostResponse> list(UUID courseUuid);

    PostResponse moderate(UUID postUuid, PostModerateRequest request);

    // Shared by both posts and comments (see PostCommentController) - the key is generated before the entity
    // exists; the client PUTs the file first, then sends this key along with the content in the post/comment creation request.
    AttachmentPresignResponse presignAttachment(AttachmentPresignRequest request);
}
