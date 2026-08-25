package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.response.EnrollmentResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.entities.enrollment.EnrollmentEntity;
import com.ThanhT.Final_project.enums.CourseStatus;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mappers.EnrollmentMapper;
import com.ThanhT.Final_project.repositories.course.CourseRepository;
import com.ThanhT.Final_project.repositories.enrollment.EnrollmentRepository;
import com.ThanhT.Final_project.service.interfaces.EnrollmentService;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class EnrollmentServiceImpl implements EnrollmentService {

    CourseRepository courseRepository;
    EnrollmentRepository enrollmentRepository;
    EnrollmentMapper enrollmentMapper;
    CurrentUserProvider currentUserProvider;

    // ================= ENROLL (khoa free) =================
    @Override
    @Transactional
    public EnrollmentResponse enrollFree(UUID courseUuid) {

        CourseEntity course = courseRepository.findByUuid(courseUuid)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));

        if (course.getStatus() != CourseStatus.PUBLISHED) {
            throw new AppException(ErrorCode.COURSE_NOT_FOUND);
        }

        if (!course.getIsFree()) {
            // Khoa co phi bat buoc di qua /cart -> /orders/checkout (Tuan 1, Ngay 7-8).
            throw new AppException(ErrorCode.COURSE_NOT_FREE);
        }

        UserEntity currentUser = currentUserProvider.getCurrentUser();

        if (enrollmentRepository.existsByUserIdAndCourseId(currentUser.getId(), course.getId())) {
            throw new AppException(ErrorCode.ALREADY_ENROLLED);
        }

        EnrollmentEntity enrollment = new EnrollmentEntity();
        enrollment.setUser(currentUser);
        enrollment.setCourse(course);

        return enrollmentMapper.toResponse(enrollmentRepository.save(enrollment));
    }

    // ================= MY ENROLLMENTS =================
    // @Transactional bat buoc: open-in-view=false, EnrollmentMapper doc lazy course.title sau khi
    // repository query da tra ve - khong co transaction se nem LazyInitializationException.
    @Override
    @Transactional
    public List<EnrollmentResponse> myEnrollments() {

        UserEntity currentUser = currentUserProvider.getCurrentUser();

        return enrollmentRepository.findByUserId(currentUser.getId()).stream()
                .map(enrollmentMapper::toResponse)
                .toList();
    }
}
