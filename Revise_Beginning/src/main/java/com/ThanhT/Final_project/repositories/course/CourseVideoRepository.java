package com.ThanhT.Final_project.repositories.course;

import com.ThanhT.Final_project.entities.course.CourseVideoEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CourseVideoRepository extends JpaRepository<CourseVideoEntity, Long> {

    List<CourseVideoEntity> findByCourseIdOrderByOrderIndexAsc(Long courseId);

    Optional<CourseVideoEntity> findByIdAndCourseId(Long id, Long courseId);

    int countByCourseId(Long courseId);
}
