package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.request.QuizCreateRequest;
import com.ThanhT.Final_project.dto.request.QuizQuestionRequest;
import com.ThanhT.Final_project.dto.request.QuizSubmitAnswerItem;
import com.ThanhT.Final_project.dto.request.QuizSubmitRequest;
import com.ThanhT.Final_project.dto.response.QuizAnswerResultResponse;
import com.ThanhT.Final_project.dto.response.QuizAttemptResultResponse;
import com.ThanhT.Final_project.dto.response.QuizResponse;
import com.ThanhT.Final_project.entities.assessment.LectureQuizEntity;
import com.ThanhT.Final_project.entities.assessment.LectureQuizQuestionEntity;
import com.ThanhT.Final_project.entities.assessment.QuizAttemptEntity;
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
import com.ThanhT.Final_project.service.interfaces.QuizService;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class QuizServiceImpl implements QuizService {

    CourseRepository courseRepository;
    CourseVideoRepository courseVideoRepository;
    LectureQuizRepository lectureQuizRepository;
    QuizAttemptRepository quizAttemptRepository;
    EnrollmentRepository enrollmentRepository;
    VideoProgressRepository videoProgressRepository;
    QuizMapper quizMapper;
    CurrentUserProvider currentUserProvider;

    // ================= CREATE OR UPDATE QUIZ =================
    @Override
    @Transactional
    public QuizResponse createOrUpdate(UUID courseUuid, Long videoId, QuizCreateRequest request) {

        CourseEntity course = requireOwnedCourse(courseUuid);
        CourseVideoEntity video = requireVideo(course, videoId);

        for (QuizQuestionRequest q : request.questions()) {
            if (q.correctOptionIndex() >= q.options().size()) {
                throw new AppException(ErrorCode.INVALID_INPUT);
            }
        }

        LectureQuizEntity quiz = lectureQuizRepository.findByVideoId(video.getId())
                .orElseGet(() -> {
                    LectureQuizEntity created = new LectureQuizEntity();
                    created.setVideo(video);
                    return created;
                });

        quiz.setTitle(request.title());
        quiz.getQuestions().clear();

        int orderIndex = 0;
        for (QuizQuestionRequest q : request.questions()) {
            LectureQuizQuestionEntity question = new LectureQuizQuestionEntity();
            question.setQuiz(quiz);
            question.setQuestionText(q.questionText());
            question.setOptions(q.options());
            question.setCorrectOptionIndex(q.correctOptionIndex());
            question.setOrderIndex(orderIndex++);
            quiz.getQuestions().add(question);
        }

        return quizMapper.toResponse(lectureQuizRepository.save(quiz));
    }

    // ================= GET FOR VIEWING (STUDENT/OWNER) =================
    @Override
    @Transactional
    public QuizResponse getForViewing(UUID courseUuid, Long videoId) {

        CourseEntity course = findCourse(courseUuid);
        requireEnrolledOrOwner(course);
        CourseVideoEntity video = requireVideo(course, videoId);

        LectureQuizEntity quiz = lectureQuizRepository.findByVideoId(video.getId())
                .orElseThrow(() -> new AppException(ErrorCode.QUIZ_NOT_FOUND));

        return quizMapper.toResponse(quiz);
    }

    // ================= SUBMIT ATTEMPT =================
    @Override
    @Transactional
    public QuizAttemptResultResponse submitAttempt(Long quizId, QuizSubmitRequest request) {

        LectureQuizEntity quiz = lectureQuizRepository.findById(quizId)
                .orElseThrow(() -> new AppException(ErrorCode.QUIZ_NOT_FOUND));

        UserEntity currentUser = currentUserProvider.getCurrentUser();
        CourseEntity course = quiz.getVideo().getCourse();

        EnrollmentEntity enrollment = enrollmentRepository.findByUserIdAndCourseId(currentUser.getId(), course.getId())
                .orElseThrow(() -> new AppException(ErrorCode.NOT_ENROLLED));

        // Viewing the questions is allowed at any time (see getForViewing), but SUBMITTING an attempt requires
        // this video to have already been watched to completion first - otherwise it would defeat the whole
        // system's "must actually watch" intent (a student could open the video, watch nothing, and take the
        // quiz immediately to unlock the next video).
        if (course.getStrictProgressEnabled()) {
            boolean videoCompleted = videoProgressRepository
                    .findByEnrollmentIdAndVideoId(enrollment.getId(), quiz.getVideo().getId())
                    .map(VideoProgressEntity::getCompleted)
                    .orElse(false);

            if (!videoCompleted) {
                throw new AppException(ErrorCode.QUIZ_VIDEO_NOT_WATCHED);
            }
        }

        Map<Long, LectureQuizQuestionEntity> questionsById = quiz.getQuestions().stream()
                .collect(Collectors.toMap(LectureQuizQuestionEntity::getId, q -> q));

        if (request.answers().size() != questionsById.size()) {
            throw new AppException(ErrorCode.QUIZ_ANSWER_MISMATCH);
        }

        List<QuizAnswerResultResponse> results = new ArrayList<>();
        int correctCount = 0;

        for (QuizSubmitAnswerItem answer : request.answers()) {
            LectureQuizQuestionEntity question = questionsById.get(answer.questionId());
            if (question == null) {
                throw new AppException(ErrorCode.QUIZ_ANSWER_MISMATCH);
            }

            boolean correct = question.getCorrectOptionIndex().equals(answer.selectedOptionIndex());
            if (correct) correctCount++;

            results.add(new QuizAnswerResultResponse(
                    question.getId(), answer.selectedOptionIndex(), question.getCorrectOptionIndex(), correct
            ));
        }

        int scorePercent = (int) Math.round(correctCount * 100.0 / questionsById.size());

        QuizAttemptEntity attempt = new QuizAttemptEntity();
        attempt.setQuiz(quiz);
        attempt.setUser(currentUser);
        attempt.setScorePercent(scorePercent);
        quizAttemptRepository.save(attempt);

        return new QuizAttemptResultResponse(scorePercent, attempt.getCompletedAt(), results);
    }

    // ================= HELPER =================

    private CourseEntity findCourse(UUID courseUuid) {
        return courseRepository.findByUuid(courseUuid)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));
    }

    private CourseEntity requireOwnedCourse(UUID courseUuid) {

        CourseEntity course = findCourse(courseUuid);
        UserEntity currentUser = currentUserProvider.getCurrentUser();

        if (!course.getInstructor().getId().equals(currentUser.getId()) && currentUser.getRole() != UserRole.ADMIN) {
            throw new AppException(ErrorCode.COURSE_NOT_OWNER);
        }

        return course;
    }

    private void requireEnrolledOrOwner(CourseEntity course) {

        UserEntity currentUser = currentUserProvider.getCurrentUser();

        boolean ownerOrAdmin = course.getInstructor().getId().equals(currentUser.getId())
                || currentUser.getRole() == UserRole.ADMIN;

        if (ownerOrAdmin) return;

        if (!enrollmentRepository.existsByUserIdAndCourseId(currentUser.getId(), course.getId())) {
            throw new AppException(ErrorCode.NOT_ENROLLED);
        }
    }

    private CourseVideoEntity requireVideo(CourseEntity course, Long videoId) {
        return courseVideoRepository.findByIdAndCourseId(videoId, course.getId())
                .orElseThrow(() -> new AppException(ErrorCode.VIDEO_NOT_FOUND));
    }
}
