package com.ThanhT.Final_project.repositories.assessment;

import com.ThanhT.Final_project.entities.assessment.ExamAttemptEntity;
import com.ThanhT.Final_project.enums.ExamAttemptStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExamAttemptRepository extends JpaRepository<ExamAttemptEntity, Long> {

    Optional<ExamAttemptEntity> findByUuid(UUID uuid);

    List<ExamAttemptEntity> findByExam_Id(Long examId);

    List<ExamAttemptEntity> findByExam_IdAndUser_Id(Long examId, Long userId);

    boolean existsByExam_IdAndUser_IdAndStatus(Long examId, Long userId, ExamAttemptStatus status);

    long countByExam_IdAndUser_IdAndStatusIn(Long examId, Long userId, List<ExamAttemptStatus> statuses);

    // Dung cho @Scheduled job tu dong nop bai khi het gio - xem ExamServiceImpl.autoSubmitExpiredAttempts.
    List<ExamAttemptEntity> findByStatusAndExpiresAtBefore(ExamAttemptStatus status, LocalDateTime cutoff);
}
