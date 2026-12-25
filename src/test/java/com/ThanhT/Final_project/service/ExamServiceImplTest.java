package com.ThanhT.Final_project.service;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.request.ExamAnswerRequest;
import com.ThanhT.Final_project.dto.request.ExamCreateRequest;
import com.ThanhT.Final_project.dto.request.ExamQuestionRequest;
import com.ThanhT.Final_project.dto.request.ProctorEventRequest;
import com.ThanhT.Final_project.dto.response.ExamAnswerResultResponse;
import com.ThanhT.Final_project.dto.response.ExamListItemResponse;
import com.ThanhT.Final_project.dto.response.ExamSubmitResultResponse;
import com.ThanhT.Final_project.entities.assessment.CourseExamEntity;
import com.ThanhT.Final_project.entities.assessment.ExamAttemptEntity;
import com.ThanhT.Final_project.entities.assessment.ExamAttemptQuestionEntity;
import com.ThanhT.Final_project.entities.assessment.ExamQuestionEntity;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.enums.ExamAttemptStatus;
import com.ThanhT.Final_project.enums.ExamType;
import com.ThanhT.Final_project.enums.ProctorEventType;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mappers.ExamMapper;
import com.ThanhT.Final_project.repositories.assessment.CourseExamRepository;
import com.ThanhT.Final_project.repositories.assessment.ExamAttemptQuestionRepository;
import com.ThanhT.Final_project.repositories.assessment.ExamAttemptRepository;
import com.ThanhT.Final_project.repositories.assessment.ExamProctorEventRepository;
import com.ThanhT.Final_project.repositories.course.CourseRepository;
import com.ThanhT.Final_project.repositories.enrollment.EnrollmentRepository;
import com.ThanhT.Final_project.service.implementation.ExamServiceImpl;
import com.ThanhT.Final_project.service.interfaces.CertificateService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExamServiceImplTest {

    @Mock
    CourseRepository courseRepository;
    @Mock
    CourseExamRepository courseExamRepository;
    @Mock
    ExamAttemptRepository examAttemptRepository;
    @Mock
    ExamAttemptQuestionRepository examAttemptQuestionRepository;
    @Mock
    ExamProctorEventRepository examProctorEventRepository;
    @Mock
    EnrollmentRepository enrollmentRepository;
    @Mock
    CurrentUserProvider currentUserProvider;
    @Mock
    CertificateService certificateService;

    ExamMapper examMapper = new ExamMapper();

    ExamServiceImpl examService;

    private void initService() {
        examService = new ExamServiceImpl(
                courseRepository, courseExamRepository, examAttemptRepository, examAttemptQuestionRepository,
                examProctorEventRepository, enrollmentRepository, examMapper, currentUserProvider, certificateService
        );
    }

    private CourseEntity course(UserEntity instructor) {
        CourseEntity course = new CourseEntity();
        course.setId(1L);
        course.setUuid(UUID.randomUUID());
        course.setInstructor(instructor);
        return course;
    }

    private CourseExamEntity exam(CourseEntity course, int maxAttempts, int passingScorePercent) {
        CourseExamEntity exam = new CourseExamEntity();
        exam.setId(50L);
        exam.setUuid(UUID.randomUUID());
        exam.setCourse(course);
        exam.setType(ExamType.FINAL);
        exam.setTitle("Final Exam");
        exam.setTimeLimitMinutes(30);
        exam.setMaxAttempts(maxAttempts);
        exam.setPassingScorePercent(passingScorePercent);
        exam.setQuestionsPerAttempt(1);
        return exam;
    }

    private ExamQuestionRequest question(String text, int correctIndex) {
        return new ExamQuestionRequest(text, List.of("A", "B", "C"), correctIndex);
    }

    // ================= CREATE OR UPDATE =================

    @Test
    void createOrUpdate_throwsCourseNotOwner_whenCallerIsNotInstructor() {
        initService();

        UserEntity owner = new UserEntity();
        owner.setId(1L);
        owner.setRole(UserRole.INSTRUCTOR);
        CourseEntity course = course(owner);

        UserEntity other = new UserEntity();
        other.setId(2L);
        other.setRole(UserRole.INSTRUCTOR);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(other);

        ExamCreateRequest request = new ExamCreateRequest(
                ExamType.FINAL, "Final", 30, 70, 2, 1, List.of(question("Q1?", 0))
        );

        assertThatThrownBy(() -> examService.createOrUpdate(course.getUuid(), request))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.COURSE_NOT_OWNER));
    }

    @Test
    void createOrUpdate_rejectsInvalidCorrectOptionIndex_outOfBounds() {
        initService();

        UserEntity instructor = new UserEntity();
        instructor.setId(1L);
        instructor.setRole(UserRole.INSTRUCTOR);
        CourseEntity course = course(instructor);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(instructor);

        ExamCreateRequest request = new ExamCreateRequest(
                ExamType.FINAL, "Final", 30, 70, 2, 1, List.of(question("Q1?", 5))
        );

        assertThatThrownBy(() -> examService.createOrUpdate(course.getUuid(), request))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT));
    }

    @Test
    void createOrUpdate_rejectsQuestionsPerAttempt_greaterThanBankSize() {
        initService();

        UserEntity instructor = new UserEntity();
        instructor.setId(1L);
        instructor.setRole(UserRole.INSTRUCTOR);
        CourseEntity course = course(instructor);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(instructor);

        ExamCreateRequest request = new ExamCreateRequest(
                ExamType.FINAL, "Final", 30, 70, 2, 5, List.of(question("Q1?", 0))
        );

        assertThatThrownBy(() -> examService.createOrUpdate(course.getUuid(), request))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.EXAM_NOT_ENOUGH_QUESTIONS));
    }

    @Test
    void createOrUpdate_replacesQuestionBank_evenWhenExamAlreadyHasAttempts() {
        initService();

        UserEntity instructor = new UserEntity();
        instructor.setId(1L);
        instructor.setRole(UserRole.INSTRUCTOR);
        CourseEntity course = course(instructor);
        CourseExamEntity existing = exam(course, 2, 70);
        ExamQuestionEntity oldQuestion = new ExamQuestionEntity();
        oldQuestion.setQuestionText("Old question");
        existing.getQuestions().add(oldQuestion);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(instructor);
        when(courseExamRepository.findByCourse_IdAndType(1L, ExamType.FINAL)).thenReturn(Optional.of(existing));
        when(courseExamRepository.save(any(CourseExamEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        // There is already an existing attempt (SUBMITTED) - because exam_attempt_questions now snapshots
        // its own content (no longer FK'd to the bank), editing/replacing the whole bank here must NOT be blocked.
        ExamCreateRequest request = new ExamCreateRequest(
                ExamType.FINAL, "Final v2", 30, 70, 2, 1, List.of(question("New Q1?", 1))
        );

        var response = examService.createOrUpdate(course.getUuid(), request);

        assertThat(response.title()).isEqualTo("Final v2");
        assertThat(response.questionBankSize()).isEqualTo(1);
        verify(examAttemptRepository, never()).findByExam_Id(any());
    }

    // ================= START =================

    @Test
    void start_throwsNotEnrolled_whenCallerNotEnrolled() {
        initService();

        UserEntity instructor = new UserEntity();
        instructor.setId(1L);
        CourseEntity course = course(instructor);
        CourseExamEntity exam = exam(course, 2, 70);

        UserEntity student = new UserEntity();
        student.setId(5L);

        when(courseExamRepository.findByUuid(exam.getUuid())).thenReturn(Optional.of(exam));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.existsByUserIdAndCourseId(5L, 1L)).thenReturn(false);

        assertThatThrownBy(() -> examService.start(exam.getUuid()))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.NOT_ENROLLED));
    }

    @Test
    void start_throwsAttemptInProgress_whenOneAlreadyOngoing() {
        initService();

        UserEntity instructor = new UserEntity();
        instructor.setId(1L);
        CourseEntity course = course(instructor);
        CourseExamEntity exam = exam(course, 2, 70);

        UserEntity student = new UserEntity();
        student.setId(5L);

        when(courseExamRepository.findByUuid(exam.getUuid())).thenReturn(Optional.of(exam));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.existsByUserIdAndCourseId(5L, 1L)).thenReturn(true);
        when(examAttemptRepository.existsByExam_IdAndUser_IdAndStatus(50L, 5L, ExamAttemptStatus.IN_PROGRESS)).thenReturn(true);

        assertThatThrownBy(() -> examService.start(exam.getUuid()))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.EXAM_ATTEMPT_IN_PROGRESS));
    }

    @Test
    void start_throwsMaxAttemptsReached_whenUsedUpAllAttempts() {
        initService();

        UserEntity instructor = new UserEntity();
        instructor.setId(1L);
        CourseEntity course = course(instructor);
        CourseExamEntity exam = exam(course, 2, 70);

        UserEntity student = new UserEntity();
        student.setId(5L);

        when(courseExamRepository.findByUuid(exam.getUuid())).thenReturn(Optional.of(exam));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.existsByUserIdAndCourseId(5L, 1L)).thenReturn(true);
        when(examAttemptRepository.existsByExam_IdAndUser_IdAndStatus(50L, 5L, ExamAttemptStatus.IN_PROGRESS)).thenReturn(false);
        when(examAttemptRepository.countByExam_IdAndUser_IdAndStatusIn(
                eq(50L), eq(5L), any())).thenReturn(2L);

        assertThatThrownBy(() -> examService.start(exam.getUuid()))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.EXAM_MAX_ATTEMPTS_REACHED));
    }

    @Test
    void start_createsAttempt_andReturnsFirstQuestion_happyPath() {
        initService();

        UserEntity instructor = new UserEntity();
        instructor.setId(1L);
        CourseEntity course = course(instructor);
        CourseExamEntity exam = exam(course, 2, 70);

        ExamQuestionEntity bankQuestion = new ExamQuestionEntity();
        bankQuestion.setId(200L);
        bankQuestion.setExam(exam);
        bankQuestion.setQuestionText("2+2=?");
        bankQuestion.setOptions(List.of("3", "4", "5"));
        bankQuestion.setCorrectOptionIndex(1);
        exam.getQuestions().add(bankQuestion);

        UserEntity student = new UserEntity();
        student.setId(5L);

        when(courseExamRepository.findByUuid(exam.getUuid())).thenReturn(Optional.of(exam));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.existsByUserIdAndCourseId(5L, 1L)).thenReturn(true);
        when(examAttemptRepository.existsByExam_IdAndUser_IdAndStatus(50L, 5L, ExamAttemptStatus.IN_PROGRESS)).thenReturn(false);
        when(examAttemptRepository.countByExam_IdAndUser_IdAndStatusIn(eq(50L), eq(5L), any())).thenReturn(0L);
        // Simulate @PrePersist (it only actually runs through real Hibernate, not when save() is mocked).
        when(examAttemptRepository.save(any(ExamAttemptEntity.class))).thenAnswer(inv -> {
            ExamAttemptEntity saved = inv.getArgument(0);
            saved.setUuid(UUID.randomUUID());
            return saved;
        });

        var result = examService.start(exam.getUuid());

        assertThat(result.attemptUuid()).isNotNull();
        assertThat(result.totalQuestions()).isEqualTo(1);
        assertThat(result.questionNumber()).isEqualTo(1);
        assertThat(result.currentQuestion().questionText()).isEqualTo("2+2=?");
        assertThat(result.currentQuestion().options()).hasSize(3);
        verify(examAttemptRepository).save(any(ExamAttemptEntity.class));
    }

    // ================= ANSWER =================

    // options/correctOptionIndex here are already a SNAPSHOT in DISPLAY order for this attempt (same
    // as ExamServiceImpl.start() saves them) - no longer need to simulate an FK to the bank or a separate shuffle table.
    private ExamAttemptEntity attemptWithOneQuestion(UserEntity student, CourseExamEntity exam, List<String> options, int correctOptionIndex) {
        ExamAttemptEntity attempt = new ExamAttemptEntity();
        attempt.setId(300L);
        attempt.setUuid(UUID.randomUUID());
        attempt.setExam(exam);
        attempt.setUser(student);
        attempt.setStatus(ExamAttemptStatus.IN_PROGRESS);
        attempt.setStartedAt(LocalDateTime.now());
        attempt.setExpiresAt(Instant.now().plus(30, ChronoUnit.MINUTES));

        ExamAttemptQuestionEntity aq = new ExamAttemptQuestionEntity();
        aq.setId(400L);
        aq.setAttempt(attempt);
        aq.setQuestionText("2+2=?");
        aq.setOptions(options);
        aq.setCorrectOptionIndex(correctOptionIndex);
        aq.setOrderIndex(0);
        attempt.getQuestions().add(aq);

        return attempt;
    }

    @Test
    void answer_marksFinished_whenLastQuestionAnswered() {
        initService();

        UserEntity student = new UserEntity();
        student.setId(5L);
        CourseEntity course = course(student);
        CourseExamEntity exam = exam(course, 2, 70);
        ExamAttemptEntity attempt = attemptWithOneQuestion(student, exam, List.of("3", "4", "5"), 1);

        when(examAttemptRepository.findByUuid(attempt.getUuid())).thenReturn(Optional.of(attempt));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(examAttemptQuestionRepository.findFirstByAttempt_IdAndSelectedOptionIndexIsNullOrderByOrderIndexAsc(300L))
                .thenReturn(Optional.of(attempt.getQuestions().get(0)))
                .thenReturn(Optional.empty());

        ExamAnswerResultResponse result = examService.answer(attempt.getUuid(), new ExamAnswerRequest(1));

        assertThat(result.finished()).isTrue();
        assertThat(result.nextQuestion()).isNull();
        verify(examAttemptQuestionRepository).save(any(ExamAttemptQuestionEntity.class));
    }

    @Test
    void answer_throwsExpired_whenPastExpiresAt() {
        initService();

        UserEntity student = new UserEntity();
        student.setId(5L);
        CourseEntity course = course(student);
        CourseExamEntity exam = exam(course, 2, 70);
        ExamAttemptEntity attempt = attemptWithOneQuestion(student, exam, List.of("3", "4", "5"), 1);
        attempt.setExpiresAt(Instant.now().minus(1, ChronoUnit.MINUTES));

        when(examAttemptRepository.findByUuid(attempt.getUuid())).thenReturn(Optional.of(attempt));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);

        assertThatThrownBy(() -> examService.answer(attempt.getUuid(), new ExamAnswerRequest(0)))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.EXAM_ATTEMPT_EXPIRED));

        verify(examAttemptQuestionRepository, never()).save(any());
    }

    @Test
    void answer_throwsAccessDenied_whenAttemptBelongsToSomeoneElse() {
        initService();

        UserEntity student = new UserEntity();
        student.setId(5L);
        CourseEntity course = course(student);
        CourseExamEntity exam = exam(course, 2, 70);
        ExamAttemptEntity attempt = attemptWithOneQuestion(student, exam, List.of("3", "4", "5"), 1);

        UserEntity attacker = new UserEntity();
        attacker.setId(999L);

        when(examAttemptRepository.findByUuid(attempt.getUuid())).thenReturn(Optional.of(attempt));
        when(currentUserProvider.getCurrentUser()).thenReturn(attacker);

        assertThatThrownBy(() -> examService.answer(attempt.getUuid(), new ExamAnswerRequest(0)))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.EXAM_ATTEMPT_ACCESS_DENIED));
    }

    // ================= SUBMIT =================

    @Test
    void submit_gradesCorrectAnswer_andMarksPassed() {
        initService();

        UserEntity student = new UserEntity();
        student.setId(5L);
        CourseEntity course = course(student);
        CourseExamEntity exam = exam(course, 2, 70);
        // Shuffled snapshot: the correct answer "4" sits at display position 2 - correct when selectedOptionIndex=2.
        ExamAttemptEntity attempt = attemptWithOneQuestion(student, exam, List.of("5", "3", "4"), 2);
        attempt.getQuestions().get(0).setSelectedOptionIndex(2);

        when(examAttemptRepository.findByUuid(attempt.getUuid())).thenReturn(Optional.of(attempt));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(examAttemptRepository.save(any(ExamAttemptEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ExamSubmitResultResponse result = examService.submit(attempt.getUuid());

        assertThat(result.scorePercent()).isEqualTo(100);
        assertThat(result.passed()).isTrue();
        assertThat(result.correctCount()).isEqualTo(1);
        assertThat(attempt.getStatus()).isEqualTo(ExamAttemptStatus.SUBMITTED);
    }

    @Test
    void submit_marksFailed_whenBelowPassingScore() {
        initService();

        UserEntity student = new UserEntity();
        student.setId(5L);
        CourseEntity course = course(student);
        CourseExamEntity exam = exam(course, 2, 70);
        ExamAttemptEntity attempt = attemptWithOneQuestion(student, exam, List.of("3", "4", "5"), 1);
        attempt.getQuestions().get(0).setSelectedOptionIndex(0); // wrong (correct is 1)

        when(examAttemptRepository.findByUuid(attempt.getUuid())).thenReturn(Optional.of(attempt));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(examAttemptRepository.save(any(ExamAttemptEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ExamSubmitResultResponse result = examService.submit(attempt.getUuid());

        assertThat(result.scorePercent()).isEqualTo(0);
        assertThat(result.passed()).isFalse();
    }

    @Test
    void submit_isIdempotent_whenAttemptAlreadySubmitted() {
        initService();

        UserEntity student = new UserEntity();
        student.setId(5L);
        CourseEntity course = course(student);
        CourseExamEntity exam = exam(course, 2, 70);
        ExamAttemptEntity attempt = attemptWithOneQuestion(student, exam, List.of("3", "4", "5"), 1);
        attempt.getQuestions().get(0).setSelectedOptionIndex(1);
        attempt.setStatus(ExamAttemptStatus.SUBMITTED);
        attempt.setScorePercent(100);
        attempt.setPassed(true);
        attempt.setSubmittedAt(LocalDateTime.now().minusMinutes(5));
        LocalDateTime originalSubmittedAt = attempt.getSubmittedAt();

        when(examAttemptRepository.findByUuid(attempt.getUuid())).thenReturn(Optional.of(attempt));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);

        ExamSubmitResultResponse result = examService.submit(attempt.getUuid());

        assertThat(result.scorePercent()).isEqualTo(100);
        assertThat(attempt.getSubmittedAt()).isEqualTo(originalSubmittedAt);
        verify(examAttemptRepository, never()).save(any());
    }

    // ================= PROCTOR EVENT =================

    @Test
    void recordProctorEvent_incrementsTabHiddenCount_whenAttemptInProgress() {
        initService();

        UserEntity student = new UserEntity();
        student.setId(5L);
        CourseEntity course = course(student);
        CourseExamEntity exam = exam(course, 2, 70);
        ExamAttemptEntity attempt = attemptWithOneQuestion(student, exam, List.of("3", "4", "5"), 1);

        when(examAttemptRepository.findByUuid(attempt.getUuid())).thenReturn(Optional.of(attempt));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);

        examService.recordProctorEvent(attempt.getUuid(), new ProctorEventRequest(ProctorEventType.TAB_HIDDEN));

        assertThat(attempt.getTabHiddenCount()).isEqualTo(1);
        verify(examProctorEventRepository).save(any());
    }

    @Test
    void recordProctorEvent_doesNothing_whenAttemptNotFound() {
        initService();

        UUID randomUuid = UUID.randomUUID();
        when(examAttemptRepository.findByUuid(randomUuid)).thenReturn(Optional.empty());

        examService.recordProctorEvent(randomUuid, new ProctorEventRequest(ProctorEventType.COPY_ATTEMPT));

        verify(examProctorEventRepository, never()).save(any());
        verify(currentUserProvider, never()).getCurrentUser();
    }

    // ================= LIST FOR STUDENT =================

    @Test
    void listForStudent_computesAttemptsRemainingAndBestScore() {
        initService();

        UserEntity instructor = new UserEntity();
        instructor.setId(1L);
        CourseEntity course = course(instructor);
        CourseExamEntity exam = exam(course, 2, 70);

        UserEntity student = new UserEntity();
        student.setId(5L);

        ExamAttemptEntity submittedLow = new ExamAttemptEntity();
        submittedLow.setStatus(ExamAttemptStatus.SUBMITTED);
        submittedLow.setScorePercent(40);
        submittedLow.setPassed(false);

        ExamAttemptEntity submittedHigh = new ExamAttemptEntity();
        submittedHigh.setStatus(ExamAttemptStatus.AUTO_SUBMITTED);
        submittedHigh.setScorePercent(90);
        submittedHigh.setPassed(true);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.existsByUserIdAndCourseId(5L, 1L)).thenReturn(true);
        when(courseExamRepository.findByCourse_Id(1L)).thenReturn(List.of(exam));
        when(examAttemptRepository.findByExam_IdAndUser_Id(50L, 5L)).thenReturn(List.of(submittedLow, submittedHigh));

        List<ExamListItemResponse> result = examService.listForStudent(course.getUuid());

        assertThat(result).hasSize(1);
        ExamListItemResponse item = result.get(0);
        assertThat(item.attemptsUsed()).isEqualTo(2);
        assertThat(item.attemptsRemaining()).isEqualTo(0);
        assertThat(item.bestScorePercent()).isEqualTo(90);
        assertThat(item.passed()).isTrue();
    }
}
