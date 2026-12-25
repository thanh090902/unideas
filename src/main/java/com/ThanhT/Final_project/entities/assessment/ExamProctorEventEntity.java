package com.ThanhT.Final_project.entities.assessment;

import com.ThanhT.Final_project.enums.ProctorEventType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

// Logs suspicious behavior for the instructor to review later - it does NOT auto-fail the attempt
// (to avoid wrongly accusing a user with 2 monitors, a network drop...). See ExamServiceImpl.recordProctorEvent.
@Entity
@Table(
        name = "exam_proctor_events",
        indexes = {
                @Index(name = "idx_exam_proctor_events_attempt_id", columnList = "attempt_id")
        }
)
@Getter
@Setter
public class ExamProctorEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @PrePersist
    protected void prePersist() {
        if (occurredAt == null) occurredAt = LocalDateTime.now();
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "attempt_id", nullable = false)
    private ExamAttemptEntity attempt;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false)
    private ProctorEventType eventType;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private LocalDateTime occurredAt;
}
