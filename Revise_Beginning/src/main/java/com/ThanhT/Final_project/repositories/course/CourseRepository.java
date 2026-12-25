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

    List<CourseEntity> findByInstructorIdOrderByCreatedAtDesc(Long instructorId);

    // CAST(:keyword AS string) bat buoc - Postgres JDBC khong tu suy ra duoc kieu cho bind param
    // dung trong LOWER()/CONCAT() khi ket hop voi ":keyword IS NULL", se nem loi "lower(bytea)".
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
}
