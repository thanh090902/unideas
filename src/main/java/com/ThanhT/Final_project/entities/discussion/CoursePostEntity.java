package com.ThanhT.Final_project.entities.discussion;

import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.enums.PostStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

// Bai viet thao luan quanh 1 khoa hoc. Moi bai di qua AI moderate + detect-urgency truoc khi co
// status cuoi cung (xem CoursePostServiceImpl) - status luu lai KET QUA, khong phai "cho duyet thu cong"
// mac dinh (giang vien/admin chi can override khi AI sai, xem PATCH /posts/{id}/moderate).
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

    // Ket qua rieng tu AI detect-urgency - tach khoi status (mot bai co the vua APPROVED vua urgent,
    // vd 1 bai chia se that su ve khung hoang tam ly nhung khong vi pham noi quy dien dan).
    @Column(name = "is_urgent", nullable = false)
    private Boolean isUrgent = false;

    // S3 key cua anh dinh kem (null = khong co anh) - chi 1 anh moi bai, resolve ra presigned GET
    // url o service layer (xem CoursePostServiceImpl), khong luu url tho (het han theo TTL).
    @Column(name = "image_key")
    private String imageKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
