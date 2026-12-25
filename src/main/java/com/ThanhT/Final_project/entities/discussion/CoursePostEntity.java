package com.ThanhT.Final_project.entities.discussion;

import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.enums.PostStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

// A discussion post around a course. Every post goes through AI moderate + detect-urgency before
// getting a final status (see CoursePostServiceImpl) - status stores the RESULT, it does not default
// to "pending manual review" (the instructor/admin only needs to override when the AI gets it wrong, see PATCH /posts/{id}/moderate).
@Entity
@Table(
        name = "course_posts",
        indexes = {
                @Index(name = "idx_course_posts_uuid", columnList = "uuid"),
                @Index(name = "idx_course_posts_course_id", columnList = "course_id")
        }
)
@Getter
@Setter
public class CoursePostEntity {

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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", nullable = false)
    private UserEntity author;

    @Column(nullable = false, columnDefinition = "text")
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PostStatus status = PostStatus.PENDING;

    // A separate result from the AI detect-urgency step - kept apart from status (a post can be both
    // APPROVED and urgent at once, e.g. a post genuinely sharing a mental health crisis that doesn't violate forum rules).
    @Column(name = "is_urgent", nullable = false)
    private Boolean isUrgent = false;

    // S3 key of the attached image (null = no image) - only 1 image per post, resolved into a presigned
    // GET url at the service layer (see CoursePostServiceImpl); the raw url isn't stored (it expires by TTL).
    @Column(name = "image_key")
    private String imageKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
