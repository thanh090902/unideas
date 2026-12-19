package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.request.ExamAnswerRequest;
import com.ThanhT.Final_project.dto.request.ExamCreateRequest;
import com.ThanhT.Final_project.dto.request.ProctorEventRequest;
import com.ThanhT.Final_project.dto.response.*;

import java.util.List;
import java.util.UUID;

public interface ExamService {

    ExamResponse createOrUpdate(UUID courseUuid, ExamCreateRequest request);

    List<ExamListItemResponse> listForStudent(UUID courseUuid);

    ExamDetailResponse getForEdit(UUID examUuid);

    ExamStartResponse start(UUID examUuid);

    ExamAnswerResultResponse answer(UUID attemptUuid, ExamAnswerRequest request);

    ExamSubmitResultResponse submit(UUID attemptUuid);

    void recordProctorEvent(UUID attemptUuid, ProctorEventRequest request);

    List<ExamAttemptSummaryResponse> instructorAttempts(UUID examUuid);
}
