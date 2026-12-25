package com.ThanhT.Final_project.entities.urgency;

import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.discussion.CoursePostEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

// Vong doi xu ly 1 canh bao khan cap: tao khi AI detect-urgency=true tren 1 CoursePost, dong ho SLA
// bat dau tinh tu notified_instructor_at. Neu qua sla_minutes ma van chua acknowledged_at thi
// @Scheduled job gui email escalation (xem UrgencyServiceImpl.escalateOverdueAlerts), set
// escalated_email_sent_at dung 1 lan (khong spam lai).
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

    // Giang vien phu trach khoa hoc tai thoi diem tao - chup lai (khong doc lai course.instructor
    // moi lan) de lich su khong doi neu quyen so huu khoa hoc thay doi sau nay.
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
