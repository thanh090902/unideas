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

    // true khi watched_seconds >= 90% duration_seconds cua video
    @Column(nullable = false)
    private Boolean completed = false;

    // Moc thoi gian lan bao cao gan nhat - dung de gioi han watched_seconds duoc phep
    // tang bao nhieu giua 2 lan goi, chan viec tua toi (seek forward) gia mao thanh "da xem".
    @Column(name = "last_reported_at")
    private LocalDateTime lastReportedAt;

    // True khi da xem lien tuc toi cuoi video o lan xem dau tien (khong tua toi). Mot khi true,
    // frontend mo khoa tua tu do de xem lai - khong bao gio bi dat lai ve false (xem Module 08).
    @Column(name = "first_pass_completed", nullable = false)
    private Boolean firstPassCompleted = false;
}
