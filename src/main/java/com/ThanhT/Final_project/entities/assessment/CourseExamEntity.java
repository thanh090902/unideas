package com.ThanhT.Final_project.entities.assessment;

import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.enums.ExamType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(
        name = "course_exams",
        indexes = {
                @Index(name = "idx_course_exams_uuid", columnList = "uuid"),
                @Index(name = "idx_course_exams_course_id", columnList = "course_id")
        }
)
@Getter
@Setter
public class CourseExamEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    private UUID uuid;

    @PrePersist
    protected void prePersist() {
        if (uuid == null) uuid = UUID.randomUUID();
        if (createdAt == null) createdAt = LocalDateTime.now();
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id", nullable = false)
    private CourseEntity course;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ExamType type;

    @Column(nullable = false, length = 200)
    private String title;

    // The server counts the exam duration from this - it doesn't trust the client's clock (see ExamAttemptEntity.expiresAt).
    @Column(name = "time_limit_minutes", nullable = false)
    private Integer timeLimitMinutes;

    @Column(name = "passing_score_percent", nullable = false)
    private Integer passingScorePercent = 70;

    @Column(name = "max_attempts", nullable = false)
    private Integer maxAttempts = 2;

    // Must be smaller than the total number of questions in the bank, so each attempt draws a different set.
    @Column(name = "questions_per_attempt", nullable = false)
    private Integer questionsPerAttempt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "exam", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ExamQuestionEntity> questions = new ArrayList<>();
}
