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

    // Post count for every course, a single query - used by AdminStatsServiceImpl (see
    // EnrollmentRepository.countByCourseGrouped() for the same reasoning/approach).
    @Query("SELECT p.course.id, COUNT(p) FROM CoursePostEntity p GROUP BY p.course.id")
    List<Object[]> countByCourseGrouped();
}
