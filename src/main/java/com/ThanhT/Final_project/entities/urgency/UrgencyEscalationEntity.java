package com.ThanhT.Final_project.entities.urgency;

import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.discussion.CoursePostEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

// The lifecycle of handling an urgent alert: created when AI detect-urgency=true on a CoursePost, the
// SLA clock starts counting from notified_instructor_at. If sla_minutes is exceeded and acknowledged_at
// is still not set, the @Scheduled job sends an escalation email (see UrgencyEscalationScheduler),
// setting escalated_email_sent_at exactly once (no repeat spamming).
@Entity
@Table(
        name = "urgency_escalations",
        indexes = {
                @Index(name = "idx_urgency_escalations_uuid", columnList = "uuid"),
                @Index(name = "idx_urgency_escalations_pending", columnList = "acknowledged_at, notified_instructor_at")
        }
)
@Getter
@Setter
public class UrgencyEscalationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    private UUID uuid;

    @PrePersist
    protected void prePersist() {
        if (uuid == null) uuid = UUID.randomUUID();
        if (notifiedInstructorAt == null) notifiedInstructorAt = LocalDateTime.now();
    }

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "post_id", nullable = false, unique = true)
    private CoursePostEntity post;

    // The instructor in charge of the course at creation time - snapshotted (not re-read from
    // course.instructor each time) so the history stays unchanged if course ownership changes later.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "instructor_id", nullable = false)
    private UserEntity instructor;

    @Column(name = "notified_instructor_at", nullable = false, updatable = false)
    private LocalDateTime notifiedInstructorAt;

    @Column(name = "sla_minutes", nullable = false)
    private Integer slaMinutes;

    @Column(name = "acknowledged_at")
    private LocalDateTime acknowledgedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "acknowledged_by_id")
    private UserEntity acknowledgedBy;

    @Column(name = "escalated_email_sent_at")
    private LocalDateTime escalatedEmailSentAt;
}
