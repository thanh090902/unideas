package com.ThanhT.Final_project.mappers;

import com.ThanhT.Final_project.dto.response.ExamAttemptSummaryResponse;
import com.ThanhT.Final_project.dto.response.ExamDetailResponse;
import com.ThanhT.Final_project.dto.response.ExamQuestionBankItemResponse;
import com.ThanhT.Final_project.dto.response.ExamQuestionViewResponse;
import com.ThanhT.Final_project.dto.response.ExamResponse;
import com.ThanhT.Final_project.entities.assessment.CourseExamEntity;
import com.ThanhT.Final_project.entities.assessment.ExamAttemptEntity;
import com.ThanhT.Final_project.entities.assessment.ExamAttemptQuestionEntity;
import com.ThanhT.Final_project.entities.assessment.ExamQuestionEntity;
import org.springframework.stereotype.Component;

@Component
public class ExamMapper {

    public ExamResponse toResponse(CourseExamEntity entity) {
        if (entity == null) return null;

        return new ExamResponse(
                entity.getUuid(),
                entity.getType(),
                entity.getTitle(),
                entity.getTimeLimitMinutes(),
                entity.getPassingScorePercent(),
                entity.getMaxAttempts(),
                entity.getQuestionsPerAttempt(),
                entity.getQuestions().size()
        );
    }

    // Only called from the Edit flow (instructor, ownership already checked at the Service level) - includes the correct answer.
    public ExamDetailResponse toDetail(CourseExamEntity entity) {
        return new ExamDetailResponse(
                entity.getUuid(),
                entity.getType(),
                entity.getTitle(),
                entity.getTimeLimitMinutes(),
                entity.getPassingScorePercent(),
                entity.getMaxAttempts(),
                entity.getQuestionsPerAttempt(),
                entity.getQuestions().stream().map(this::toBankItem).toList()
        );
    }

    private ExamQuestionBankItemResponse toBankItem(ExamQuestionEntity question) {
        return new ExamQuestionBankItemResponse(
                question.getQuestionText(),
                question.getOptions(),
                question.getCorrectOptionIndex()
        );
    }

    // options are this attempt's own snapshot (already shuffled) - never includes correctOptionIndex.
    public ExamQuestionViewResponse toQuestionView(ExamAttemptQuestionEntity attemptQuestion) {
        return new ExamQuestionViewResponse(
                attemptQuestion.getId(),
                attemptQuestion.getQuestionText(),
                attemptQuestion.getOptions()
        );
    }

    public ExamAttemptSummaryResponse toAttemptSummary(ExamAttemptEntity attempt) {
        return new ExamAttemptSummaryResponse(
                attempt.getUser().getUsername(),
                attempt.getUser().getFullName(),
                attempt.getStatus(),
                attempt.getScorePercent(),
                attempt.getPassed(),
                attempt.getTabHiddenCount(),
                attempt.getFullscreenExitCount(),
                attempt.getSubmittedAt()
        );
    }
}
