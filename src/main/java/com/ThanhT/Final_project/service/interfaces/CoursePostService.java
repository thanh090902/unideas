package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.request.PostCreateRequest;
import com.ThanhT.Final_project.dto.request.PostModerateRequest;
import com.ThanhT.Final_project.dto.response.PostResponse;

import java.util.List;
import java.util.UUID;

public interface CoursePostService {

    PostResponse create(UUID courseUuid, PostCreateRequest request);

    List<PostResponse> list(UUID courseUuid);

    PostResponse moderate(UUID postUuid, PostModerateRequest request);
}
