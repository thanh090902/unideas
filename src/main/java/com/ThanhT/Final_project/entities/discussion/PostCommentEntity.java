package com.ThanhT.Final_project.entities.discussion;

import com.ThanhT.Final_project.entities.auth.UserEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "post_comments",
        indexes = {
                @Index(name = "idx_post_comments_uuid", columnList = "uuid"),
                @Index(name = "idx_post_comments_post_id", columnList = "post_id")
        }
)
@Getter
@Setter
public class PostCommentEntity {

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
    @JoinColumn(name = "post_id", nullable = false)
    private CoursePostEntity post;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", nullable = false)
    private UserEntity author;

    @Column(nullable = false, columnDefinition = "text")
    private String content;

    // null = comment cap 0 (top-level). Khac null = reply cap 1 - PostCommentServiceImpl.create()
    // tu choi gan parent cho 1 comment da co parent roi (khong cho reply-vao-reply, xem Module 05).
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_comment_id")
    private PostCommentEntity parentComment;

    // S3 key cua anh dinh kem (null = khong co anh) - cung quy uoc voi CoursePostEntity.imageKey.
    @Column(name = "image_key")
    private String imageKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
