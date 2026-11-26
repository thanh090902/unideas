package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.course.CourseCheerEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.entities.enrollment.EnrollmentEntity;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mq.cheer.CheerEventProducer;
import com.ThanhT.Final_project.repositories.course.CourseCheerRepository;
import com.ThanhT.Final_project.repositories.course.CourseRepository;
import com.ThanhT.Final_project.repositories.enrollment.EnrollmentRepository;
import com.ThanhT.Final_project.service.interfaces.CheerService;
import com.ThanhT.Final_project.service.interfaces.NotificationService;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CheerServiceImpl implements CheerService {

    CourseRepository courseRepository;
    CourseCheerRepository courseCheerRepository;
    EnrollmentRepository enrollmentRepository;
    CurrentUserProvider currentUserProvider;
    NotificationService notificationService;
    CheerEventProducer cheerEventProducer;

    private static final String CHEER_MESSAGE = "Keep going! 💪";

    // ================= CHEER =================
    @Override
    @Transactional
    public void cheer(UUID courseUuid) {

        CourseEntity course = courseRepository.findByUuid(courseUuid)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));

        UserEntity currentUser = currentUserProvider.getCurrentUser();
        boolean allowed = course.getInstructor().getId().equals(currentUser.getId())
                || currentUser.getRole() == UserRole.ADMIN;
        if (!allowed) {
            throw new AppException(ErrorCode.CHEER_NOT_ALLOWED);
        }

        CourseCheerEntity cheer = new CourseCheerEntity();
        cheer.setCourse(course);
        cheer.setInstructor(currentUser);
        cheer.setMessage(CHEER_MESSAGE);
        courseCheerRepository.save(cheer);

        // Thong bao in-app day ngay qua WS (re, da chung minh dung o notifyNewPost/notifyNewComment) -
        // chi phan gui mail moi can xep hang qua MQ (xem CheerEmailListener).
        for (EnrollmentEntity enrollment : enrollmentRepository.findByCourse_Id(course.getId())) {
            notificationService.notifyCheer(enrollment.getUser(), cheer);
        }

        cheerEventProducer.publishCheerSent(cheer.getId());
    }
}
