package com.ThanhT.Final_project.repositories.course;

import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.enums.CourseStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CourseRepository extends JpaRepository<CourseEntity, Long> {

    Optional<CourseEntity> findByUuid(UUID uuid);

    boolean existsBySlug(String slug);

    boolean existsByCategory_Id(Long categoryId);

    List<CourseEntity> findByInstructorIdOrderByCreatedAtDesc(Long instructorId);

    // CAST(:keyword AS string) is required - Postgres JDBC can't infer the type for a bind param
    // used inside LOWER()/CONCAT() when combined with ":keyword IS NULL", it throws a "lower(bytea)"
    // error otherwise.
    @Query("""
            SELECT c FROM CourseEntity c
            WHERE c.status = :status
              AND (:keyword IS NULL OR LOWER(c.title) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%')))
              AND (:categoryId IS NULL OR c.category.id = :categoryId)
            """)
    Page<CourseEntity> search(
            @Param("status") CourseStatus status,
            @Param("keyword") String keyword,
            @Param("categoryId") Long categoryId,
            Pageable pageable
    );

    // Admin: lists EVERY course regardless of status/owner, each filter criterion is independent (null = skip).
    @Query("""
            SELECT c FROM CourseEntity c
            WHERE (:status IS NULL OR c.status = :status)
              AND (:keyword IS NULL OR LOWER(c.title) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%')))
              AND (:categoryId IS NULL OR c.category.id = :categoryId)
              AND (:instructorUuid IS NULL OR c.instructor.uuid = :instructorUuid)
            """)
    Page<CourseEntity> adminSearch(
            @Param("status") CourseStatus status,
            @Param("keyword") String keyword,
            @Param("categoryId") Long categoryId,
            @Param("instructorUuid") UUID instructorUuid,
            Pageable pageable
    );
}
