package com.ThanhT.Final_project.repositories.course;

import com.ThanhT.Final_project.entities.course.CourseRatingEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CourseRatingRepository extends JpaRepository<CourseRatingEntity, Long> {

    Optional<CourseRatingEntity> findByCourse_IdAndUser_Id(Long courseId, Long userId);

    Page<CourseRatingEntity> findByCourse_UuidOrderByCreatedAtDesc(UUID courseUuid, Pageable pageable);

    List<CourseRatingEntity> findByCourse_Id(Long courseId);

    // Tra ve [courseId, avgRating, ratingCount] cho moi khoa hoc co >=1 rating - dung mot query
    // thay vi N+1 cho AdminStatsServiceImpl va CourseRatingServiceImpl.getSummary().
    @Query("SELECT r.course.id, AVG(r.rating), COUNT(r) FROM CourseRatingEntity r GROUP BY r.course.id")
    List<Object[]> aggregateByCourse();
}
