package com.ThanhT.Final_project.entities.course;

import com.ThanhT.Final_project.entities.auth.UserEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

// 1 dong moi lan giang vien bam nut "Co vu" cho 1 khoa hoc - audit + la noi MQ event tham chieu toi
// (xem CheerServiceImpl, CheerEmailListener) de listener tu truy lai danh sach hoc vien enroll.
@Entity
@Table(name = "course_cheers")
@Getter
@Setter
public class CourseCheerEntity {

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
    @JoinColumn(name = "instructor_id", nullable = false)
    private UserEntity instructor;

    @Column(nullable = false, length = 200)
    private String message;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
