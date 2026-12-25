package com.ThanhT.Final_project.entities.enrollment;

import com.ThanhT.Final_project.entities.course.CourseVideoEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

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

    // true when watched_seconds >= 90% of the video's duration_seconds
    @Column(nullable = false)
    private Boolean completed = false;

    // Timestamp of the most recent report - used to limit how much watched_seconds is allowed to
    // increase between 2 calls, blocking seeking forward from being faked as "watched".
    @Column(name = "last_reported_at")
    private LocalDateTime lastReportedAt;

    // True when the video was watched continuously to the end on the first pass (no seeking forward).
    // Once true, the frontend unlocks free seeking for rewatching - it is never reset back to false (see Module 08).
    @Column(name = "first_pass_completed", nullable = false)
    private Boolean firstPassCompleted = false;
}
