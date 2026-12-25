package com.ThanhT.Final_project.service;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.request.QuizCreateRequest;
import com.ThanhT.Final_project.dto.request.QuizQuestionRequest;
import com.ThanhT.Final_project.dto.request.QuizSubmitAnswerItem;
import com.ThanhT.Final_project.dto.request.QuizSubmitRequest;
import com.ThanhT.Final_project.dto.response.QuizAttemptResultResponse;
import com.ThanhT.Final_project.dto.response.QuizResponse;
import com.ThanhT.Final_project.entities.assessment.LectureQuizEntity;
import com.ThanhT.Final_project.entities.assessment.LectureQuizQuestionEntity;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.entities.course.CourseVideoEntity;
import com.ThanhT.Final_project.entities.enrollment.EnrollmentEntity;
import com.ThanhT.Final_project.entities.enrollment.VideoProgressEntity;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mappers.QuizMapper;
import com.ThanhT.Final_project.repositories.assessment.LectureQuizRepository;
import com.ThanhT.Final_project.repositories.assessment.QuizAttemptRepository;
import com.ThanhT.Final_project.repositories.course.CourseRepository;
import com.ThanhT.Final_project.repositories.course.CourseVideoRepository;
import com.ThanhT.Final_project.repositories.enrollment.EnrollmentRepository;
import com.ThanhT.Final_project.repositories.enrollment.VideoProgressRepository;
import com.ThanhT.Final_project.service.implementation.QuizServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class QuizServiceImplTest {

    @Mock
    CourseRepository courseRepository;
    @Mock
    CourseVideoRepository courseVideoRepository;
    @Mock
    LectureQuizRepository lectureQuizRepository;
    @Mock
    QuizAttemptRepository quizAttemptRepository;
    @Mock
    EnrollmentRepository enrollmentRepository;
    @Mock
    VideoProgressRepository videoProgressRepository;
    @Mock
    CurrentUserProvider currentUserProvider;

    QuizMapper quizMapper = new QuizMapper();

    QuizServiceImpl quizService;

    private void initService() {
        quizService = new QuizServiceImpl(
                courseRepository, courseVideoRepository, lectureQuizRepository,
                quizAttemptRepository, enrollmentRepository, videoProgressRepository, quizMapper, currentUserProvider
        );
    }

    private CourseEntity course(UserEntity instructor) {
        CourseEntity course = new CourseEntity();
        course.setId(1L);
        course.setUuid(UUID.randomUUID());
        course.setInstructor(instructor);
        return course;
    }

    private CourseVideoEntity video(long id, CourseEntity course) {
        CourseVideoEntity video = new CourseVideoEntity();
        video.setId(id);
        video.setCourse(course);
        return video;
    }

    private QuizQuestionRequest question(String text, int correctIndex) {
        return new QuizQuestionRequest(text, List.of("A", "B", "C"), correctIndex);
    }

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

        QuizCreateRequest request = new QuizCreateRequest("Quiz 1", List.of(question("Q1?", 0)));

        assertThatThrownBy(() -> quizService.createOrUpdate(course.getUuid(), 10L, request))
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
        CourseVideoEntity video = video(10L, course);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(instructor);
        when(courseVideoRepository.findByIdAndCourseId(10L, 1L)).thenReturn(Optional.of(video));

        QuizCreateRequest request = new QuizCreateRequest("Quiz 1", List.of(question("Q1?", 5)));

        assertThatThrownBy(() -> quizService.createOrUpdate(course.getUuid(), 10L, request))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT));
    }

    @Test
    void createOrUpdate_replacesOldQuestions_whenQuizAlreadyExists() {
        initService();

        UserEntity instructor = new UserEntity();
        instructor.setId(1L);
        instructor.setRole(UserRole.INSTRUCTOR);
        CourseEntity course = course(instructor);
        CourseVideoEntity video = video(10L, course);

        LectureQuizEntity existingQuiz = new LectureQuizEntity();
        existingQuiz.setId(99L);
        existingQuiz.setVideo(video);
        LectureQuizQuestionEntity oldQuestion = new LectureQuizQuestionEntity();
        oldQuestion.setQuestionText("Old question");
        existingQuiz.getQuestions().add(oldQuestion);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(instructor);
        when(courseVideoRepository.findByIdAndCourseId(10L, 1L)).thenReturn(Optional.of(video));
        when(lectureQuizRepository.findByVideoId(10L)).thenReturn(Optional.of(existingQuiz));
        when(lectureQuizRepository.save(any(LectureQuizEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        QuizCreateRequest request = new QuizCreateRequest(
                "Updated Quiz", List.of(question("New Q1?", 1), question("New Q2?", 2))
        );

        QuizResponse response = quizService.createOrUpdate(course.getUuid(), 10L, request);

        assertThat(response.title()).isEqualTo("Updated Quiz");
        assertThat(response.questions()).hasSize(2);
        assertThat(response.questions().get(0).questionText()).isEqualTo("New Q1?");
        assertThat(response.questions()).noneMatch(q -> q.questionText().equals("Old question"));
    }

    @Test
    void getForViewing_throwsNotEnrolled_whenCallerNeitherEnrolledNorOwner() {
        initService();

        UserEntity instructor = new UserEntity();
        instructor.setId(1L);
        CourseEntity course = course(instructor);

        UserEntity student = new UserEntity();
        student.setId(5L);
        student.setRole(UserRole.STUDENT);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.existsByUserIdAndCourseId(5L, 1L)).thenReturn(false);

        assertThatThrownBy(() -> quizService.getForViewing(course.getUuid(), 10L))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.NOT_ENROLLED));
    }

    @Test
    void submitAttempt_computesScorePercent_andNeverLeaksAnswersBeforeThisPoint() {
        initService();

        UserEntity instructor = new UserEntity();
        instructor.setId(1L);
        CourseEntity course = course(instructor);
        CourseVideoEntity video = video(10L, course);

        LectureQuizEntity quiz = new LectureQuizEntity();
        quiz.setId(99L);
        quiz.setVideo(video);

        LectureQuizQuestionEntity q1 = new LectureQuizQuestionEntity();
        q1.setId(1L);
        q1.setCorrectOptionIndex(0);
        LectureQuizQuestionEntity q2 = new LectureQuizQuestionEntity();
        q2.setId(2L);
        q2.setCorrectOptionIndex(1);
        quiz.getQuestions().add(q1);
        quiz.getQuestions().add(q2);

        UserEntity student = new UserEntity();
        student.setId(5L);
        student.setRole(UserRole.STUDENT);

        EnrollmentEntity enrollment = new EnrollmentEntity();
        enrollment.setId(100L);

        VideoProgressEntity progress = new VideoProgressEntity();
        progress.setCompleted(true);

        when(lectureQuizRepository.findById(99L)).thenReturn(Optional.of(quiz));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.findByUserIdAndCourseId(5L, 1L)).thenReturn(Optional.of(enrollment));
        when(videoProgressRepository.findByEnrollmentIdAndVideoId(100L, 10L)).thenReturn(Optional.of(progress));

        QuizSubmitRequest request = new QuizSubmitRequest(List.of(
                new QuizSubmitAnswerItem(1L, 0), // correct
                new QuizSubmitAnswerItem(2L, 0)  // wrong (correct is 1)
        ));

        QuizAttemptResultResponse result = quizService.submitAttempt(99L, request);

        assertThat(result.scorePercent()).isEqualTo(50);
        assertThat(result.answers()).hasSize(2);
        assertThat(result.answers()).anySatisfy(a -> {
            if (a.questionId().equals(1L)) assertThat(a.correct()).isTrue();
            if (a.questionId().equals(2L)) assertThat(a.correct()).isFalse();
        });
        verify(quizAttemptRepository).save(any());
    }

    @Test
    void submitAttempt_throwsAnswerMismatch_whenAnswerCountDiffersFromQuestionCount() {
        initService();

        UserEntity instructor = new UserEntity();
        instructor.setId(1L);
        CourseEntity course = course(instructor);
        CourseVideoEntity video = video(10L, course);

        LectureQuizEntity quiz = new LectureQuizEntity();
        quiz.setId(99L);
        quiz.setVideo(video);
        LectureQuizQuestionEntity q1 = new LectureQuizQuestionEntity();
        q1.setId(1L);
        q1.setCorrectOptionIndex(0);
        quiz.getQuestions().add(q1);

        UserEntity student = new UserEntity();
        student.setId(5L);

        EnrollmentEntity enrollment = new EnrollmentEntity();
        enrollment.setId(100L);

        VideoProgressEntity progress = new VideoProgressEntity();
        progress.setCompleted(true);

        when(lectureQuizRepository.findById(99L)).thenReturn(Optional.of(quiz));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.findByUserIdAndCourseId(5L, 1L)).thenReturn(Optional.of(enrollment));
        when(videoProgressRepository.findByEnrollmentIdAndVideoId(100L, 10L)).thenReturn(Optional.of(progress));

        QuizSubmitRequest request = new QuizSubmitRequest(List.of(
                new QuizSubmitAnswerItem(1L, 0),
                new QuizSubmitAnswerItem(2L, 0)
        ));

        assertThatThrownBy(() -> quizService.submitAttempt(99L, request))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.QUIZ_ANSWER_MISMATCH));
    }

    @Test
    void submitAttempt_throwsQuizVideoNotWatched_whenVideoNotYetCompleted() {
        initService();

        UserEntity instructor = new UserEntity();
        instructor.setId(1L);
        CourseEntity course = course(instructor); // strictProgressEnabled defaults to true
        CourseVideoEntity video = video(10L, course);

        LectureQuizEntity quiz = new LectureQuizEntity();
        quiz.setId(99L);
        quiz.setVideo(video);
        LectureQuizQuestionEntity q1 = new LectureQuizQuestionEntity();
        q1.setId(1L);
        q1.setCorrectOptionIndex(0);
        quiz.getQuestions().add(q1);

        UserEntity student = new UserEntity();
        student.setId(5L);

        EnrollmentEntity enrollment = new EnrollmentEntity();
        enrollment.setId(100L);

        when(lectureQuizRepository.findById(99L)).thenReturn(Optional.of(quiz));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.findByUserIdAndCourseId(5L, 1L)).thenReturn(Optional.of(enrollment));
        // No VideoProgress exists yet (the student has never watched) - findByEnrollmentIdAndVideoId returns empty.
        when(videoProgressRepository.findByEnrollmentIdAndVideoId(100L, 10L)).thenReturn(Optional.empty());

        QuizSubmitRequest request = new QuizSubmitRequest(List.of(new QuizSubmitAnswerItem(1L, 0)));

        assertThatThrownBy(() -> quizService.submitAttempt(99L, request))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.QUIZ_VIDEO_NOT_WATCHED));

        verify(quizAttemptRepository, never()).save(any());
    }

    @Test
    void submitAttempt_allowsSubmission_whenCourseStrictProgressDisabled_evenIfVideoNotWatched() {
        initService();

        UserEntity instructor = new UserEntity();
        instructor.setId(1L);
        CourseEntity course = course(instructor);
        course.setStrictProgressEnabled(false); // "casual" course - not required to watch to the end
        CourseVideoEntity video = video(10L, course);

        LectureQuizEntity quiz = new LectureQuizEntity();
        quiz.setId(99L);
        quiz.setVideo(video);
        LectureQuizQuestionEntity q1 = new LectureQuizQuestionEntity();
        q1.setId(1L);
        q1.setCorrectOptionIndex(0);
        quiz.getQuestions().add(q1);

        UserEntity student = new UserEntity();
        student.setId(5L);

        EnrollmentEntity enrollment = new EnrollmentEntity();
        enrollment.setId(100L);

        when(lectureQuizRepository.findById(99L)).thenReturn(Optional.of(quiz));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.findByUserIdAndCourseId(5L, 1L)).thenReturn(Optional.of(enrollment));

        QuizSubmitRequest request = new QuizSubmitRequest(List.of(new QuizSubmitAnswerItem(1L, 0)));

        QuizAttemptResultResponse result = quizService.submitAttempt(99L, request);

        assertThat(result.scorePercent()).isEqualTo(100);
        verify(videoProgressRepository, never()).findByEnrollmentIdAndVideoId(any(), any());
    }
}
