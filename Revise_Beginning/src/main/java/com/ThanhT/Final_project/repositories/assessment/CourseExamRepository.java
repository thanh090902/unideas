package com.ThanhT.Final_project.repositories.assessment;

import com.ThanhT.Final_project.entities.assessment.CourseExamEntity;
import com.ThanhT.Final_project.enums.ExamType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CourseExamRepository extends JpaRepository<CourseExamEntity, Long> {

    Optional<CourseExamEntity> findByUuid(UUID uuid);

    Optional<CourseExamEntity> findByCourse_IdAndType(Long courseId, ExamType type);

    List<CourseExamEntity> findByCourse_Id(Long courseId);
}
