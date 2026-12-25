package com.ThanhT.Final_project.repositories.enrollment;

import com.ThanhT.Final_project.entities.enrollment.VideoProgressEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VideoProgressRepository extends JpaRepository<VideoProgressEntity, Long> {

    Optional<VideoProgressEntity> findByEnrollmentIdAndVideoId(Long enrollmentId, Long videoId);

    List<VideoProgressEntity> findByEnrollmentId(Long enrollmentId);

    void deleteByVideoId(Long videoId);
}
