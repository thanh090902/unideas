package com.ThanhT.Final_project.repositories.discussion;

import com.ThanhT.Final_project.entities.discussion.CoursePostEntity;
import com.ThanhT.Final_project.enums.PostStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CoursePostRepository extends JpaRepository<CoursePostEntity, Long> {

    Optional<CoursePostEntity> findByUuid(UUID uuid);

    List<CoursePostEntity> findByCourse_IdOrderByCreatedAtDesc(Long courseId);

    List<CoursePostEntity> findByCourse_IdAndStatusOrderByCreatedAtDesc(Long courseId, PostStatus status);

    // So bai post cho moi khoa hoc, mot query duy nhat - dung cho AdminStatsServiceImpl (xem
    // EnrollmentRepository.countByCourseGrouped() cho cung ly do/cach lam).
    @Query("SELECT p.course.id, COUNT(p) FROM CoursePostEntity p GROUP BY p.course.id")
    List<Object[]> countByCourseGrouped();
}
