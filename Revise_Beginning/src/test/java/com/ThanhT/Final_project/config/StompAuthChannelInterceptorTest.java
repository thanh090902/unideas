package com.ThanhT.Final_project.config;

import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.repositories.auth.UserRepository;
import com.ThanhT.Final_project.repositories.course.CourseRepository;
import com.ThanhT.Final_project.repositories.enrollment.EnrollmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.Collections;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StompAuthChannelInterceptorTest {

    @Mock
    JwtService jwtService;
    @Mock
    UserRepository userRepository;
    @Mock
    CourseRepository courseRepository;
    @Mock
    EnrollmentRepository enrollmentRepository;
    @Mock
    MessageChannel channel;

    StompAuthChannelInterceptor interceptor;

    UUID courseUuid = UUID.randomUUID();
    UUID instructorUuid = UUID.randomUUID();
    UserEntity instructor;
    UserEntity student;
    UserEntity admin;
    UserEntity unrelatedStudent;
    CourseEntity course;

    @BeforeEach
    void setUp() {
        interceptor = new StompAuthChannelInterceptor(jwtService, userRepository, courseRepository, enrollmentRepository);

        instructor = new UserEntity();
        instructor.setId(1L);
        instructor.setUuid(instructorUuid);
        instructor.setUsername("instructor1");
        instructor.setRole(UserRole.INSTRUCTOR);

        student = new UserEntity();
        student.setId(2L);
        student.setUuid(UUID.randomUUID());
        student.setUsername("student1");
        student.setRole(UserRole.STUDENT);

        admin = new UserEntity();
        admin.setId(3L);
        admin.setUuid(UUID.randomUUID());
        admin.setUsername("admin1");
        admin.setRole(UserRole.ADMIN);

        unrelatedStudent = new UserEntity();
        unrelatedStudent.setId(4L);
        unrelatedStudent.setUuid(UUID.randomUUID());
        unrelatedStudent.setUsername("student2");
        unrelatedStudent.setRole(UserRole.STUDENT);

        course = new CourseEntity();
        course.setId(10L);
        course.setUuid(courseUuid);
        course.setInstructor(instructor);
    }

    // ================= COURSE DISCUSSION TOPIC =================

    @Test
    void subscribeToDiscussionTopic_allowed_whenUserIsEnrolled() {
        when(userRepository.findByUsername("student1")).thenReturn(Optional.of(student));
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(enrollmentRepository.existsByUserIdAndCourseId(2L, 10L)).thenReturn(true);

        interceptor.preSend(subscribeMessage("/topic/course." + courseUuid + ".discussion", student.getUsername()), channel);
        // khong nem exception la da pass
    }

    @Test
    void subscribeToDiscussionTopic_allowed_whenUserIsCourseOwner() {
        when(userRepository.findByUsername("instructor1")).thenReturn(Optional.of(instructor));
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));

        interceptor.preSend(subscribeMessage("/topic/course." + courseUuid + ".discussion", instructor.getUsername()), channel);
    }

    @Test
    void subscribeToDiscussionTopic_allowed_whenUserIsAdmin() {
        when(userRepository.findByUsername("admin1")).thenReturn(Optional.of(admin));
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));

        interceptor.preSend(subscribeMessage("/topic/course." + courseUuid + ".discussion", admin.getUsername()), channel);
    }

    @Test
    void subscribeToDiscussionTopic_denied_whenUserIsNotEnrolledOwnerOrAdmin() {
        when(userRepository.findByUsername("student2")).thenReturn(Optional.of(unrelatedStudent));
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(enrollmentRepository.existsByUserIdAndCourseId(4L, 10L)).thenReturn(false);

        assertThatThrownBy(() -> interceptor.preSend(
                subscribeMessage("/topic/course." + courseUuid + ".discussion", unrelatedStudent.getUsername()), channel))
                .isInstanceOf(MessagingException.class);
    }

    @Test
    void subscribeToDiscussionTopic_denied_whenUnauthenticated() {
        Message<byte[]> message = subscribeMessageNoUser("/topic/course." + courseUuid + ".discussion");

        assertThatThrownBy(() -> interceptor.preSend(message, channel))
                .isInstanceOf(MessagingException.class);
    }

    // ================= URGENT TOPIC (regression - hanh vi cu khong doi) =================

    @Test
    void subscribeToUrgentTopic_allowed_whenUserIsOwningInstructor() {
        when(userRepository.findByUsername("instructor1")).thenReturn(Optional.of(instructor));

        interceptor.preSend(subscribeMessage("/topic/instructor." + instructorUuid + ".urgent", instructor.getUsername()), channel);
    }

    @Test
    void subscribeToUrgentTopic_allowed_whenUserIsAdmin() {
        when(userRepository.findByUsername("admin1")).thenReturn(Optional.of(admin));

        interceptor.preSend(subscribeMessage("/topic/instructor." + instructorUuid + ".urgent", admin.getUsername()), channel);
    }

    @Test
    void subscribeToUrgentTopic_denied_whenUserIsDifferentInstructor() {
        UserEntity otherInstructor = new UserEntity();
        otherInstructor.setId(5L);
        otherInstructor.setUuid(UUID.randomUUID());
        otherInstructor.setUsername("instructor2");
        otherInstructor.setRole(UserRole.INSTRUCTOR);
        when(userRepository.findByUsername("instructor2")).thenReturn(Optional.of(otherInstructor));

        assertThatThrownBy(() -> interceptor.preSend(
                subscribeMessage("/topic/instructor." + instructorUuid + ".urgent", otherInstructor.getUsername()), channel))
                .isInstanceOf(MessagingException.class);
    }

    // ================= USER NOTIFICATIONS TOPIC =================

    @Test
    void subscribeToNotificationsTopic_allowed_whenUserIsOwner() {
        when(userRepository.findByUsername("student1")).thenReturn(Optional.of(student));

        interceptor.preSend(subscribeMessage("/topic/user." + student.getUuid() + ".notifications", student.getUsername()), channel);
    }

    @Test
    void subscribeToNotificationsTopic_allowed_whenUserIsAdmin() {
        when(userRepository.findByUsername("admin1")).thenReturn(Optional.of(admin));

        interceptor.preSend(subscribeMessage("/topic/user." + student.getUuid() + ".notifications", admin.getUsername()), channel);
    }

    @Test
    void subscribeToNotificationsTopic_denied_whenUserIsSomeoneElse() {
        when(userRepository.findByUsername("student2")).thenReturn(Optional.of(unrelatedStudent));

        assertThatThrownBy(() -> interceptor.preSend(
                subscribeMessage("/topic/user." + student.getUuid() + ".notifications", unrelatedStudent.getUsername()), channel))
                .isInstanceOf(MessagingException.class);
    }

    // ================= UNRELATED TOPIC =================

    @Test
    void subscribeToUnrelatedTopic_isLetThrough_noRuleApplied() {
        // Khong stub bat ky repository nao - neu interceptor co goi nham vao mot trong 2 luat
        // tren thi test se that bai do NPE/UnnecessaryStubbing, chung minh khong co rule nao ap dung.
        Message<byte[]> message = subscribeMessage("/topic/something-else", "student1");
        assertThat(interceptor.preSend(message, channel)).isEqualTo(message);
    }

    private Message<byte[]> subscribeMessage(String destination, String username) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination(destination);
        accessor.setUser(new UsernamePasswordAuthenticationToken(username, null, Collections.emptyList()));
        accessor.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    private Message<byte[]> subscribeMessageNoUser(String destination) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination(destination);
        accessor.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }
}
