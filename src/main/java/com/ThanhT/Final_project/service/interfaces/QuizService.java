package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.request.QuizCreateRequest;
import com.ThanhT.Final_project.dto.request.QuizSubmitRequest;
import com.ThanhT.Final_project.dto.response.QuizAttemptResultResponse;
import com.ThanhT.Final_project.dto.response.QuizResponse;

import java.util.UUID;

public interface QuizService {

    QuizResponse createOrUpdate(UUID courseUuid, Long videoId, QuizCreateRequest request);

    QuizResponse getForViewing(UUID courseUuid, Long videoId);

    QuizAttemptResultResponse submitAttempt(Long quizId, QuizSubmitRequest request);
}
