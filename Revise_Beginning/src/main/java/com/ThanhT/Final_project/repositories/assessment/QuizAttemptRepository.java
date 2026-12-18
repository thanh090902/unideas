package com.ThanhT.Final_project.repositories.assessment;

import com.ThanhT.Final_project.entities.assessment.QuizAttemptEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuizAttemptRepository extends JpaRepository<QuizAttemptEntity, Long> {

    boolean existsByQuiz_IdAndUser_Id(Long quizId, Long userId);

    void deleteByQuiz_Id(Long quizId);
}
