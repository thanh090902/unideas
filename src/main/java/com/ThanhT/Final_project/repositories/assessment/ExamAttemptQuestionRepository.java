package com.ThanhT.Final_project.repositories.assessment;

import com.ThanhT.Final_project.entities.assessment.ExamAttemptQuestionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ExamAttemptQuestionRepository extends JpaRepository<ExamAttemptQuestionEntity, Long> {

    // The next unanswered question, in strict order - the student can't go back to a previous question.
    Optional<ExamAttemptQuestionEntity> findFirstByAttempt_IdAndSelectedOptionIndexIsNullOrderByOrderIndexAsc(Long attemptId);
}
