package com.ThanhT.Final_project.repositories.assessment;

import com.ThanhT.Final_project.entities.assessment.ExamAttemptQuestionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ExamAttemptQuestionRepository extends JpaRepository<ExamAttemptQuestionEntity, Long> {

    // Cau hoi ke tiep chua tra loi, theo dung thu tu - hoc vien khong the quay lai cau truoc.
    Optional<ExamAttemptQuestionEntity> findFirstByAttempt_IdAndSelectedOptionIndexIsNullOrderByOrderIndexAsc(Long attemptId);

}
