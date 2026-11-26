package com.ThanhT.Final_project.service;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.response.UrgencyQueueItemResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.entities.discussion.CoursePostEntity;
import com.ThanhT.Final_project.entities.urgency.UrgencyEscalationEntity;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mail.EmailTemplateBuilder;
import com.ThanhT.Final_project.mappers.UrgencyMapper;
import com.ThanhT.Final_project.repositories.urgency.UrgencyEscalationRepository;
import com.ThanhT.Final_project.service.implementation.UrgencyServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UrgencyServiceImplTest {

    @Mock
    UrgencyEscalationRepository urgencyEscalationRepository;
    @Mock
    CurrentUserProvider currentUserProvider;
    @Mock
    JavaMailSender mailSender;
    @Mock
    EmailTemplateBuilder emailTemplateBuilder;

    UrgencyMapper urgencyMapper = new UrgencyMapper();

    UrgencyServiceImpl urgencyService;

    UserEntity instructor;
    UserEntity otherInstructor;
    UserEntity admin;
    CourseEntity course;
    CoursePostEntity post;

    @BeforeEach
    void setUp() {
        urgencyService = new UrgencyServiceImpl(urgencyEscalationRepository, urgencyMapper, currentUserProvider, mailSender, emailTemplateBuilder);
        setMailFrom(urgencyService, "no-reply@unideas.dev");
        setFrontendBaseUrl(urgencyService, "http://localhost:3000");

        instructor = new UserEntity();
        instructor.setId(1L);
        instructor.setUuid(UUID.randomUUID());
        instructor.setRole(UserRole.INSTRUCTOR);
        instructor.setFullName("Instructor A");
        instructor.setEmail("instructor@unideas.dev");

        otherInstructor = new UserEntity();
        otherInstructor.setId(2L);
        otherInstructor.setUuid(UUID.randomUUID());
        otherInstructor.setRole(UserRole.INSTRUCTOR);
        otherInstructor.setFullName("Instructor B");

        admin = new UserEntity();
        admin.setId(3L);
        admin.setUuid(UUID.randomUUID());
        admin.setRole(UserRole.ADMIN);
        admin.setFullName("Admin");

        course = new CourseEntity();
        course.setId(10L);
        course.setUuid(UUID.randomUUID());
        course.setInstructor(instructor);
        course.setTitle("Java co ban");

        post = new CoursePostEntity();
        post.setId(100L);
        post.setUuid(UUID.randomUUID());
        post.setCourse(course);
        post.setAuthor(instructor);
        post.setContent("bai viet khan cap");
    }

    private void setMailFrom(UrgencyServiceImpl target, String value) {
        setField(target, "mailFrom", value);
    }

    private void setFrontendBaseUrl(UrgencyServiceImpl target, String value) {
        setField(target, "frontendBaseUrl", value);
    }

    private void setField(UrgencyServiceImpl target, String fieldName, String value) {
        try {
            var field = UrgencyServiceImpl.class.getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void listQueue_admin_seesAllEscalations() {
        when(currentUserProvider.getCurrentUser()).thenReturn(admin);
        when(urgencyEscalationRepository.findAll()).thenReturn(List.of(escalation(instructor, null)));

        List<UrgencyQueueItemResponse> result = urgencyService.listQueue(false);

        assertThat(result).hasSize(1);
        verify(urgencyEscalationRepository, never()).findByInstructor_IdOrderByNotifiedInstructorAtDesc(any());
    }

    @Test
    void listQueue_instructor_seesOnlyOwnEscalations() {
        when(currentUserProvider.getCurrentUser()).thenReturn(instructor);
        when(urgencyEscalationRepository.findByInstructor_IdOrderByNotifiedInstructorAtDesc(1L))
                .thenReturn(List.of(escalation(instructor, null)));

        List<UrgencyQueueItemResponse> result = urgencyService.listQueue(false);

        assertThat(result).hasSize(1);
    }

    @Test
    void listQueue_onlyPendingTrue_filtersOutAcknowledged() {
        when(currentUserProvider.getCurrentUser()).thenReturn(instructor);
        when(urgencyEscalationRepository.findByInstructor_IdOrderByNotifiedInstructorAtDesc(1L))
                .thenReturn(List.of(escalation(instructor, null), escalation(instructor, LocalDateTime.now())));

        List<UrgencyQueueItemResponse> result = urgencyService.listQueue(true);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).acknowledgedAt()).isNull();
    }

    @Test
    void acknowledge_marksAcknowledged_whenCallerIsOwningInstructor() {
        UrgencyEscalationEntity escalation = escalation(instructor, null);
        when(urgencyEscalationRepository.findByUuid(escalation.getUuid())).thenReturn(Optional.of(escalation));
        when(currentUserProvider.getCurrentUser()).thenReturn(instructor);

        UrgencyQueueItemResponse response = urgencyService.acknowledge(escalation.getUuid());

        assertThat(response.acknowledgedAt()).isNotNull();
        assertThat(escalation.getAcknowledgedBy()).isEqualTo(instructor);
        verify(urgencyEscalationRepository).save(escalation);
    }

    @Test
    void acknowledge_allowsAdmin_evenIfNotOwningInstructor() {
        UrgencyEscalationEntity escalation = escalation(instructor, null);
        when(urgencyEscalationRepository.findByUuid(escalation.getUuid())).thenReturn(Optional.of(escalation));
        when(currentUserProvider.getCurrentUser()).thenReturn(admin);

        UrgencyQueueItemResponse response = urgencyService.acknowledge(escalation.getUuid());

        assertThat(response.acknowledgedAt()).isNotNull();
    }

    @Test
    void acknowledge_throwsNotOwner_whenCallerIsDifferentInstructor() {
        UrgencyEscalationEntity escalation = escalation(instructor, null);
        when(urgencyEscalationRepository.findByUuid(escalation.getUuid())).thenReturn(Optional.of(escalation));
        when(currentUserProvider.getCurrentUser()).thenReturn(otherInstructor);

        assertThatThrownBy(() -> urgencyService.acknowledge(escalation.getUuid()))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.URGENCY_NOT_OWNER);
    }

    @Test
    void acknowledge_throwsAlreadyAcknowledged_whenAlreadySet() {
        UrgencyEscalationEntity escalation = escalation(instructor, LocalDateTime.now());
        when(urgencyEscalationRepository.findByUuid(escalation.getUuid())).thenReturn(Optional.of(escalation));
        when(currentUserProvider.getCurrentUser()).thenReturn(instructor);

        assertThatThrownBy(() -> urgencyService.acknowledge(escalation.getUuid()))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.URGENCY_ALREADY_ACKNOWLEDGED);
    }

    @Test
    void acknowledge_throws_whenEscalationNotFound() {
        UUID id = UUID.randomUUID();
        when(urgencyEscalationRepository.findByUuid(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> urgencyService.acknowledge(id))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.URGENCY_ESCALATION_NOT_FOUND);
    }

    @Test
    void escalateOverdueAlerts_sendsEmail_whenSlaDeadlinePassed() {
        UrgencyEscalationEntity escalation = escalation(instructor, null);
        escalation.setNotifiedInstructorAt(LocalDateTime.now().minusMinutes(200));
        escalation.setSlaMinutes(120);
        when(urgencyEscalationRepository.findByAcknowledgedAtIsNullAndEscalatedEmailSentAtIsNull())
                .thenReturn(List.of(escalation));

        urgencyService.escalateOverdueAlerts();

        verify(emailTemplateBuilder).send(eq(mailSender), any(), eq(instructor.getEmail()), any(), any(), any(), any(), any());
        assertThat(escalation.getEscalatedEmailSentAt()).isNotNull();
        verify(urgencyEscalationRepository).save(escalation);
    }

    @Test
    void escalateOverdueAlerts_skips_whenSlaDeadlineNotYetPassed() {
        UrgencyEscalationEntity escalation = escalation(instructor, null);
        escalation.setNotifiedInstructorAt(LocalDateTime.now().minusMinutes(10));
        escalation.setSlaMinutes(120);
        when(urgencyEscalationRepository.findByAcknowledgedAtIsNullAndEscalatedEmailSentAtIsNull())
                .thenReturn(List.of(escalation));

        urgencyService.escalateOverdueAlerts();

        verify(emailTemplateBuilder, never()).send(any(), any(), any(), any(), any(), any(), any(), any());
        verify(urgencyEscalationRepository, never()).save(any());
    }

    @Test
    void escalateOverdueAlerts_stillMarksSent_whenMailSenderThrows() {
        UrgencyEscalationEntity escalation = escalation(instructor, null);
        escalation.setNotifiedInstructorAt(LocalDateTime.now().minusMinutes(200));
        escalation.setSlaMinutes(120);
        when(urgencyEscalationRepository.findByAcknowledgedAtIsNullAndEscalatedEmailSentAtIsNull())
                .thenReturn(List.of(escalation));
        doThrow(new RuntimeException("SMTP chua cau hinh")).when(emailTemplateBuilder)
                .send(any(), any(), any(), any(), any(), any(), any(), any());

        urgencyService.escalateOverdueAlerts();

        // Fail-gracefully: loi gui mail khong duoc lam sap job, va van tiep tuc luu escalatedEmailSentAt
        assertThat(escalation.getEscalatedEmailSentAt()).isNotNull();
        verify(urgencyEscalationRepository).save(escalation);
    }

    private UrgencyEscalationEntity escalation(UserEntity owningInstructor, LocalDateTime acknowledgedAt) {
        UrgencyEscalationEntity e = new UrgencyEscalationEntity();
        e.setId((long) (Math.random() * 100000));
        e.setUuid(UUID.randomUUID());
        e.setPost(post);
        e.setInstructor(owningInstructor);
        e.setNotifiedInstructorAt(LocalDateTime.now());
        e.setSlaMinutes(120);
        e.setAcknowledgedAt(acknowledgedAt);
        return e;
    }
}
