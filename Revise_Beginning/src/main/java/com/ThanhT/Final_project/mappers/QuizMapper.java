package com.ThanhT.Final_project.mappers;

import com.ThanhT.Final_project.dto.response.QuizQuestionResponse;
import com.ThanhT.Final_project.dto.response.QuizResponse;
import com.ThanhT.Final_project.entities.assessment.LectureQuizEntity;
import com.ThanhT.Final_project.entities.assessment.LectureQuizQuestionEntity;
import org.springframework.stereotype.Component;

@Component
public class QuizMapper {

    // Khong bao gio dua correctOptionIndex vao day - xem LectureQuizQuestionEntity.correctOptionIndex.
    public QuizResponse toResponse(LectureQuizEntity entity) {
        if (entity == null) return null;

        return new QuizResponse(
                entity.getId(),
                entity.getTitle(),
                entity.getQuestions().stream().map(this::toQuestionResponse).toList()
        );
    }

    private QuizQuestionResponse toQuestionResponse(LectureQuizQuestionEntity question) {
        return new QuizQuestionResponse(
                question.getId(),
                question.getQuestionText(),
                question.getOptions(),
                question.getOrderIndex()
        );
    }
}
