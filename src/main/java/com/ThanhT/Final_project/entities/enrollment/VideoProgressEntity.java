package com.ThanhT.Final_project.entities.enrollment;

import com.ThanhT.Final_project.entities.course.CourseVideoEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(
        name = "video_progress",
        indexes = {
                @Index(name = "idx_video_progress_enrollment_id", columnList = "enrollment_id")
        }
)
@Getter
@Setter
public class VideoProgressEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "enrollment_id", nullable = false)
    private EnrollmentEntity enrollment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "video_id", nullable = false)
    private CourseVideoEntity video;

    @Column(name = "watched_seconds", nullable = false)
    private Integer watchedSeconds = 0;

    // true khi watched_seconds >= 90% duration_seconds cua video
    @Column(nullable = false)
    private Boolean completed = false;
}
