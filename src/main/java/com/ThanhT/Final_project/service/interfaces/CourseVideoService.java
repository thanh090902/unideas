package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.request.VideoCompleteRequest;
import com.ThanhT.Final_project.dto.request.VideoPresignRequest;
import com.ThanhT.Final_project.dto.request.VideoProgressRequest;
import com.ThanhT.Final_project.dto.request.VideoUpdateRequest;
import com.ThanhT.Final_project.dto.response.CourseVideoResponse;
import com.ThanhT.Final_project.dto.response.EnrollmentResponse;
import com.ThanhT.Final_project.dto.response.VideoPresignResponse;

import java.util.List;
import java.util.UUID;

public interface CourseVideoService {

    VideoPresignResponse requestUpload(UUID courseUuid, VideoPresignRequest request);

    CourseVideoResponse completeUpload(UUID courseUuid, Long videoId, VideoCompleteRequest request);

    List<CourseVideoResponse> listForViewing(UUID courseUuid);

    EnrollmentResponse recordProgress(UUID courseUuid, Long videoId, VideoProgressRequest request);

    CourseVideoResponse updateVideo(UUID courseUuid, Long videoId, VideoUpdateRequest request);

    void deleteVideo(UUID courseUuid, Long videoId);
}
