package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.request.CommentCreateRequest;
import com.ThanhT.Final_project.dto.response.CommentResponse;

import java.util.List;
import java.util.UUID;

public interface PostCommentService {

    CommentResponse create(UUID postUuid, CommentCreateRequest request);

    List<CommentResponse> list(UUID postUuid);
}
