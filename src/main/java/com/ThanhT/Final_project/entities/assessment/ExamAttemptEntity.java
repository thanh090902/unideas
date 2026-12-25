package com.ThanhT.Final_project.entities.assessment;

import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.enums.ExamAttemptStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(
        name = "exam_attempts",
        indexes = {
                @Index(name = "idx_exam_attempts_uuid", columnList = "uuid"),
                @Index(name = "idx_exam_attempts_exam_user", columnList = "exam_id, user_id"),
                @Index(name = "idx_exam_attempts_status_expires", columnList = "status, expires_at")
        }
)
@Getter
@Setter
public class ExamAttemptEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    private UUID uuid;

    @PrePersist
    protected void prePersist() {
        if (uuid == null) uuid = UUID.randomUUID();
        if (startedAt == null) startedAt = LocalDateTime.now();
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "exam_id", nullable = false)
    private CourseExamEntity exam;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ExamAttemptStatus status = ExamAttemptStatus.IN_PROGRESS;

    @Column(name = "started_at", nullable = false, updatable = false)
    private LocalDateTime startedAt;

    // = started_at + exam.timeLimitMinutes, set by the server when the attempt is created - cannot be changed afterward.
    // Uses Instant (an absolute UTC timestamp), NOT LocalDateTime - the frontend parses this ISO string
    // with new Date(), and if the 'Z'/offset suffix is missing the browser misinterprets it as the
    // client machine's local time instead of UTC. The backend runs on Render in UTC while the browser in
    // Vietnam is UTC+7, so the exam ended up being treated as already expired right at the start (a real
    // bug that happened on 09/20).
    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "score_percent")
    private Integer scorePercent;

    private Boolean passed;

    @Column(name = "tab_hidden_count", nullable = false)
    private Integer tabHiddenCount = 0;

    @Column(name = "fullscreen_exit_count", nullable = false)
    private Integer fullscreenExitCount = 0;

    @OneToMany(mappedBy = "attempt", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orderIndex ASC")
    private List<ExamAttemptQuestionEntity> questions = new ArrayList<>();
}
