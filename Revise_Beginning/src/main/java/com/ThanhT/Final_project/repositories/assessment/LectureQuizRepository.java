package com.ThanhT.Final_project.repositories.assessment;

import com.ThanhT.Final_project.entities.assessment.LectureQuizEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LectureQuizRepository extends JpaRepository<LectureQuizEntity, Long> {

    Optional<LectureQuizEntity> findByVideoId(Long videoId);
}
