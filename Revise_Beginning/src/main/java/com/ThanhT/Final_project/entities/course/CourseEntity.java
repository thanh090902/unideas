package com.ThanhT.Final_project.entities.course;

import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.enums.CourseStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "courses",
        indexes = {
                @Index(name = "idx_courses_uuid", columnList = "uuid"),
                @Index(name = "idx_courses_slug", columnList = "slug"),
                @Index(name = "idx_courses_status", columnList = "status")
        }
)
@Getter
@Setter
public class CourseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    private UUID uuid;

    @PrePersist
    protected void prePersist() {
        if (uuid == null) uuid = UUID.randomUUID();
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void preUpdate() {
        updatedAt = LocalDateTime.now();
    }

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, unique = true, length = 220)
    private String slug;

    @Column(columnDefinition = "TEXT")
    private String description;

    // Gia tri URL tho (go tay) - giu lai de tuong thich nguoc, khong con nhap qua form nua.
    @Column(name = "thumbnail_url")
    private String thumbnailUrl;

    // Object key trong S3 (dang courses/{uuid}/thumbnail) - khi co gia tri nay, backend presign GET
    // tu day thay vi dung thumbnailUrl tho (xem CourseServiceImpl.resolveThumbnailUrl).
    @Column(name = "thumbnail_key")
    private String thumbnailKey;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private CategoryEntity category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "instructor_id", nullable = false)
    private UserEntity instructor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CourseStatus status = CourseStatus.DRAFT;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price = BigDecimal.ZERO;

    @Column(nullable = false, length = 3)
    private String currency = "USD";

    // Luu cung thay vi tinh tren fly de trang danh sach query nhanh - dong bo lai moi khi price doi.
    @Column(name = "is_free", nullable = false)
    private Boolean isFree = true;

    @Column(name = "completion_threshold_percent", nullable = false)
    private Integer completionThresholdPercent = 90;

    // Tat de cho phep tua tu do + khong bat buoc xem het truoc khi nop quiz - xem
    // CourseVideoServiceImpl/QuizServiceImpl. Mac dinh bat (giu nguyen do nghiem ngat).
    @Column(name = "strict_progress_enabled", nullable = false)
    private Boolean strictProgressEnabled = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
