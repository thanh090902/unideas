package com.ThanhT.Final_project.repositories.enrollment;

import com.ThanhT.Final_project.entities.enrollment.EnrollmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface EnrollmentRepository extends JpaRepository<EnrollmentEntity, Long> {

    Optional<EnrollmentEntity> findByUserIdAndCourseId(Long userId, Long courseId);

    boolean existsByUserIdAndCourseId(Long userId, Long courseId);

    List<EnrollmentEntity> findByUserId(Long userId);

    List<EnrollmentEntity> findByCourse_Id(Long courseId);

    // So thanh vien (member count) cho moi khoa hoc, mot query duy nhat - dung cho AdminStatsServiceImpl
    // thay vi goi findByCourse_Id().size() tung khoa hoc (N+1).
    @Query("SELECT e.course.id, COUNT(e) FROM EnrollmentEntity e GROUP BY e.course.id")
    List<Object[]> countByCourseGrouped();
}
