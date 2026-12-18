package com.ThanhT.Final_project.entities.assessment;

import com.ThanhT.Final_project.entities.auth.UserEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "quiz_attempts",
        indexes = {
                @Index(name = "idx_quiz_attempts_quiz_user", columnList = "quiz_id, user_id")
        }
)
@Getter
@Setter
public class QuizAttemptEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @PrePersist
    protected void prePersist() {
        if (completedAt == null) completedAt = LocalDateTime.now();
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "quiz_id", nullable = false)
    private LectureQuizEntity quiz;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Column(name = "score_percent", nullable = false)
    private Integer scorePercent;

    @Column(name = "completed_at", nullable = false, updatable = false)
    private LocalDateTime completedAt;
}
