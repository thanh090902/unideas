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

    // = started_at + exam.timeLimitMinutes, server set luc tao attempt - khong doi duoc sau do.
    // Dung Instant (co moc thoi gian tuyet doi UTC), KHONG dung LocalDateTime - frontend parse chuoi
    // ISO nay bang new Date(), neu thieu hau to 'Z'/offset thi trinh duyet hieu nham la gio dia
    // phuong cua may client thay vi UTC. Backend chay tren Render o mui gio UTC con trinh duyet o
    // Viet Nam la UTC+7 nen bai thi bi coi la het han ngay khi vua bat dau (bug that da xay ra 20/09).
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
