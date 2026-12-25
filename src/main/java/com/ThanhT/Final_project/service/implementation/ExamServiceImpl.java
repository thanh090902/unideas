package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.request.ExamAnswerRequest;
import com.ThanhT.Final_project.dto.request.ExamCreateRequest;
import com.ThanhT.Final_project.dto.request.ExamQuestionRequest;
import com.ThanhT.Final_project.dto.request.ProctorEventRequest;
import com.ThanhT.Final_project.dto.response.*;
import com.ThanhT.Final_project.entities.assessment.CourseExamEntity;
import com.ThanhT.Final_project.entities.assessment.ExamAttemptEntity;
import com.ThanhT.Final_project.entities.assessment.ExamAttemptQuestionEntity;
import com.ThanhT.Final_project.entities.assessment.ExamProctorEventEntity;
import com.ThanhT.Final_project.entities.assessment.ExamQuestionEntity;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.enums.ExamAttemptStatus;
import com.ThanhT.Final_project.enums.ExamType;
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
import com.ThanhT.Final_project.service.interfaces.CertificateService;
import com.ThanhT.Final_project.service.interfaces.ExamService;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ExamServiceImpl implements ExamService {

    CourseRepository courseRepository;
    CourseExamRepository courseExamRepository;
    ExamAttemptRepository examAttemptRepository;
    ExamAttemptQuestionRepository examAttemptQuestionRepository;
    ExamProctorEventRepository examProctorEventRepository;
    EnrollmentRepository enrollmentRepository;
    ExamMapper examMapper;
    CurrentUserProvider currentUserProvider;
    CertificateService certificateService;

    // ================= CREATE OR UPDATE EXAM =================
    @Override
    @Transactional
    public ExamResponse createOrUpdate(UUID courseUuid, ExamCreateRequest request) {

        CourseEntity course = requireOwnedCourse(courseUuid);

        for (ExamQuestionRequest q : request.questions()) {
            if (q.correctOptionIndex() >= q.options().size()) {
                throw new AppException(ErrorCode.INVALID_INPUT);
            }
        }
        if (request.questionsPerAttempt() > request.questions().size()) {
            throw new AppException(ErrorCode.EXAM_NOT_ENOUGH_QUESTIONS);
        }

        CourseExamEntity exam = courseExamRepository.findByCourse_IdAndType(course.getId(), request.type())
                .orElseGet(() -> {
                    CourseExamEntity created = new CourseExamEntity();
                    created.setCourse(course);
                    created.setType(request.type());
                    return created;
                });

        // Safe to edit at any time: exam_attempt_questions snapshots the question content right when
        // the attempt starts (see start()), and no longer holds an FK to the live question bank - editing
        // /deleting here doesn't touch the grading history of previous attempts.
        exam.setTitle(request.title());
        exam.setTimeLimitMinutes(request.timeLimitMinutes());
        exam.setPassingScorePercent(request.passingScorePercent());
        exam.setMaxAttempts(request.maxAttempts());
        exam.setQuestionsPerAttempt(request.questionsPerAttempt());
        exam.getQuestions().clear();

        for (ExamQuestionRequest q : request.questions()) {
            ExamQuestionEntity question = new ExamQuestionEntity();
            question.setExam(exam);
            question.setQuestionText(q.questionText());
            question.setOptions(q.options());
            question.setCorrectOptionIndex(q.correctOptionIndex());
            exam.getQuestions().add(question);
        }

        return examMapper.toResponse(courseExamRepository.save(exam));
    }

    // ================= LIST FOR STUDENT (attempts used/remaining) =================
    @Override
    @Transactional
    public List<ExamListItemResponse> listForStudent(UUID courseUuid) {

        CourseEntity course = findCourse(courseUuid);
        requireEnrolledOrOwner(course);
        UserEntity currentUser = currentUserProvider.getCurrentUser();

        List<ExamListItemResponse> result = new ArrayList<>();
        for (CourseExamEntity exam : courseExamRepository.findByCourse_Id(course.getId())) {

            List<ExamAttemptEntity> attempts = examAttemptRepository
                    .findByExam_IdAndUser_Id(exam.getId(), currentUser.getId());

            int used = (int) attempts.stream()
                    .filter(a -> a.getStatus() == ExamAttemptStatus.SUBMITTED || a.getStatus() == ExamAttemptStatus.AUTO_SUBMITTED)
                    .count();
            int remaining = Math.max(0, exam.getMaxAttempts() - used);
            Integer best = attempts.stream()
                    .map(ExamAttemptEntity::getScorePercent)
                    .filter(Objects::nonNull)
                    .max(Integer::compareTo)
                    .orElse(null);
            boolean passed = attempts.stream().anyMatch(a -> Boolean.TRUE.equals(a.getPassed()));

            result.add(new ExamListItemResponse(examMapper.toResponse(exam), used, remaining, best, passed));
        }
        return result;
    }

    // ================= GET FOR EDIT (instructor, includes answers to repopulate the form) =================
    @Override
    @Transactional
    public ExamDetailResponse getForEdit(UUID examUuid) {

        CourseExamEntity exam = findExamByUuid(examUuid);
        requireOwnedCourse(exam.getCourse().getUuid());

        return examMapper.toDetail(exam);
    }

    // ================= START ATTEMPT =================
    @Override
    @Transactional
    public ExamStartResponse start(UUID examUuid) {

        CourseExamEntity exam = findExamByUuid(examUuid);
        CourseEntity course = exam.getCourse();
        UserEntity currentUser = currentUserProvider.getCurrentUser();

        if (!enrollmentRepository.existsByUserIdAndCourseId(currentUser.getId(), course.getId())) {
            throw new AppException(ErrorCode.NOT_ENROLLED);
        }
        if (examAttemptRepository.existsByExam_IdAndUser_IdAndStatus(exam.getId(), currentUser.getId(), ExamAttemptStatus.IN_PROGRESS)) {
            throw new AppException(ErrorCode.EXAM_ATTEMPT_IN_PROGRESS);
        }

        long used = examAttemptRepository.countByExam_IdAndUser_IdAndStatusIn(
                exam.getId(), currentUser.getId(),
                List.of(ExamAttemptStatus.SUBMITTED, ExamAttemptStatus.AUTO_SUBMITTED));
        if (used >= exam.getMaxAttempts()) {
            throw new AppException(ErrorCode.EXAM_MAX_ATTEMPTS_REACHED);
        }

        List<ExamQuestionEntity> bank = exam.getQuestions();
        if (bank.size() < exam.getQuestionsPerAttempt()) {
            throw new AppException(ErrorCode.EXAM_NOT_ENOUGH_QUESTIONS);
        }

        List<ExamQuestionEntity> shuffledBank = new ArrayList<>(bank);
        java.util.Collections.shuffle(shuffledBank);
        List<ExamQuestionEntity> selected = shuffledBank.subList(0, exam.getQuestionsPerAttempt());

        ExamAttemptEntity attempt = new ExamAttemptEntity();
        attempt.setExam(exam);
        attempt.setUser(currentUser);
        attempt.setStatus(ExamAttemptStatus.IN_PROGRESS);
        attempt.setStartedAt(LocalDateTime.now());
        // Instant (absolute UTC timestamp) - do NOT use LocalDateTime, see the explanation on ExamAttemptEntity.expiresAt.
        attempt.setExpiresAt(Instant.now().plus(exam.getTimeLimitMinutes(), ChronoUnit.MINUTES));

        int orderIndex = 0;
        for (ExamQuestionEntity question : selected) {
            List<Integer> shuffledIndices = shuffledIndices(question.getOptions().size());
            List<String> shuffledOptions = shuffledIndices.stream().map(question.getOptions()::get).toList();

            ExamAttemptQuestionEntity aq = new ExamAttemptQuestionEntity();
            aq.setAttempt(attempt);
            aq.setQuestionText(question.getQuestionText());
            aq.setOptions(shuffledOptions);
            aq.setCorrectOptionIndex(shuffledIndices.indexOf(question.getCorrectOptionIndex()));
            aq.setOrderIndex(orderIndex++);
            attempt.getQuestions().add(aq);
        }

        examAttemptRepository.save(attempt);

        ExamAttemptQuestionEntity first = attempt.getQuestions().get(0);
        return new ExamStartResponse(attempt.getUuid(), attempt.getExpiresAt(), examMapper.toQuestionView(first), 1, selected.size());
    }

    // ================= ANSWER CURRENT QUESTION =================
    @Override
    @Transactional
    public ExamAnswerResultResponse answer(UUID attemptUuid, ExamAnswerRequest request) {

        ExamAttemptEntity attempt = findAttemptByUuid(attemptUuid);
        requireOwnAttempt(attempt);

        if (attempt.getStatus() != ExamAttemptStatus.IN_PROGRESS) {
            throw new AppException(ErrorCode.EXAM_ATTEMPT_NOT_IN_PROGRESS);
        }
        if (Instant.now().isAfter(attempt.getExpiresAt())) {
            throw new AppException(ErrorCode.EXAM_ATTEMPT_EXPIRED);
        }

        ExamAttemptQuestionEntity current = examAttemptQuestionRepository
                .findFirstByAttempt_IdAndSelectedOptionIndexIsNullOrderByOrderIndexAsc(attempt.getId())
                .orElseThrow(() -> new AppException(ErrorCode.EXAM_ALL_QUESTIONS_ANSWERED));

        if (request.selectedOptionIndex() >= current.getOptions().size()) {
            throw new AppException(ErrorCode.INVALID_INPUT);
        }

        current.setSelectedOptionIndex(request.selectedOptionIndex());
        examAttemptQuestionRepository.save(current);

        int total = attempt.getQuestions().size();
        Optional<ExamAttemptQuestionEntity> next = examAttemptQuestionRepository
                .findFirstByAttempt_IdAndSelectedOptionIndexIsNullOrderByOrderIndexAsc(attempt.getId());

        if (next.isPresent()) {
            return new ExamAnswerResultResponse(false, examMapper.toQuestionView(next.get()), next.get().getOrderIndex() + 1, total);
        }
        return new ExamAnswerResultResponse(true, null, total, total);
    }

    // ================= SUBMIT ATTEMPT =================
    @Override
    @Transactional
    public ExamSubmitResultResponse submit(UUID attemptUuid) {

        ExamAttemptEntity attempt = findAttemptByUuid(attemptUuid);
        requireOwnAttempt(attempt);

        if (attempt.getStatus() == ExamAttemptStatus.VOIDED) {
            throw new AppException(ErrorCode.EXAM_ATTEMPT_NOT_IN_PROGRESS);
        }
        // Idempotent: calling submit again on an already-graded attempt just returns the old result, doesn't re-grade.
        if (attempt.getStatus() == ExamAttemptStatus.IN_PROGRESS) {
            gradeAttempt(attempt, ExamAttemptStatus.SUBMITTED);
            examAttemptRepository.save(attempt);
        }

        int total = attempt.getQuestions().size();
        int correct = countCorrect(attempt);
        return new ExamSubmitResultResponse(attempt.getScorePercent(), attempt.getPassed(), correct, total, attempt.getSubmittedAt());
    }

    // ================= PROCTOR EVENT (fire-and-forget) =================
    @Override
    @Transactional
    public void recordProctorEvent(UUID attemptUuid, ProctorEventRequest request) {

        Optional<ExamAttemptEntity> maybeAttempt = examAttemptRepository.findByUuid(attemptUuid);
        if (maybeAttempt.isEmpty()) return;

        ExamAttemptEntity attempt = maybeAttempt.get();
        UserEntity currentUser = currentUserProvider.getCurrentUser();
        if (!attempt.getUser().getId().equals(currentUser.getId())) {
            throw new AppException(ErrorCode.EXAM_ATTEMPT_ACCESS_DENIED);
        }
        // If the attempt is already finished (submitted/time's up), the event no longer means anything for the attempt - ignore it.
        if (attempt.getStatus() != ExamAttemptStatus.IN_PROGRESS) return;

        switch (request.eventType()) {
            case TAB_HIDDEN -> attempt.setTabHiddenCount(attempt.getTabHiddenCount() + 1);
            case FULLSCREEN_EXIT -> attempt.setFullscreenExitCount(attempt.getFullscreenExitCount() + 1);
            default -> { /* COPY_ATTEMPT / PASTE_ATTEMPT: logged only, no dedicated counter column for these */ }
        }
        examAttemptRepository.save(attempt);

        ExamProctorEventEntity event = new ExamProctorEventEntity();
        event.setAttempt(attempt);
        event.setEventType(request.eventType());
        examProctorEventRepository.save(event);
    }

    // ================= INSTRUCTOR DASHBOARD =================
    @Override
    @Transactional
    public List<ExamAttemptSummaryResponse> instructorAttempts(UUID examUuid) {

        CourseExamEntity exam = findExamByUuid(examUuid);
        requireOwnedCourse(exam.getCourse().getUuid());

        return examAttemptRepository.findByExam_Id(exam.getId()).stream()
                .map(examMapper::toAttemptSummary)
                .toList();
    }

    // ================= AUTO-SUBMIT ON EXPIRY =================
    // The server is always the source of truth for time - a client closing/losing connection can't
    // leave an attempt "stuck" in IN_PROGRESS forever; this job scans every minute and auto-submits
    // whatever questions were answered.
    @Scheduled(fixedRate = 60000)
    @Transactional
    public void autoSubmitExpiredAttempts() {
        List<ExamAttemptEntity> expired = examAttemptRepository
                .findByStatusAndExpiresAtBefore(ExamAttemptStatus.IN_PROGRESS, Instant.now());

        if (expired.isEmpty()) return;

        for (ExamAttemptEntity attempt : expired) {
            gradeAttempt(attempt, ExamAttemptStatus.AUTO_SUBMITTED);
        }
        examAttemptRepository.saveAll(expired);
    }

    // ================= HELPER =================

    private void gradeAttempt(ExamAttemptEntity attempt, ExamAttemptStatus finalStatus) {
        int total = attempt.getQuestions().size();
        int correct = countCorrect(attempt);
        int scorePercent = total == 0 ? 0 : (int) Math.round(correct * 100.0 / total);

        attempt.setScorePercent(scorePercent);
        boolean passed = scorePercent >= attempt.getExam().getPassingScorePercent();
        attempt.setPassed(passed);
        attempt.setStatus(finalStatus);
        attempt.setSubmittedAt(LocalDateTime.now());

        if (passed && attempt.getExam().getType() == ExamType.FINAL) {
            certificateService.onFinalExamPassed(attempt.getUser().getId(), attempt.getExam().getCourse().getId());
        }
    }

    private int countCorrect(ExamAttemptEntity attempt) {
        int correct = 0;
        for (ExamAttemptQuestionEntity aq : attempt.getQuestions()) {
            if (aq.getSelectedOptionIndex() != null && aq.getSelectedOptionIndex().equals(aq.getCorrectOptionIndex())) {
                correct++;
            }
        }
        return correct;
    }

    private List<Integer> shuffledIndices(int size) {
        List<Integer> indices = new ArrayList<>();
        for (int i = 0; i < size; i++) indices.add(i);
        java.util.Collections.shuffle(indices);
        return indices;
    }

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

    private CourseExamEntity findExamByUuid(UUID examUuid) {
        return courseExamRepository.findByUuid(examUuid)
                .orElseThrow(() -> new AppException(ErrorCode.EXAM_NOT_FOUND));
    }

    private ExamAttemptEntity findAttemptByUuid(UUID attemptUuid) {
        return examAttemptRepository.findByUuid(attemptUuid)
                .orElseThrow(() -> new AppException(ErrorCode.EXAM_ATTEMPT_NOT_FOUND));
    }

    private void requireOwnAttempt(ExamAttemptEntity attempt) {
        UserEntity currentUser = currentUserProvider.getCurrentUser();
        if (!attempt.getUser().getId().equals(currentUser.getId())) {
            throw new AppException(ErrorCode.EXAM_ATTEMPT_ACCESS_DENIED);
        }
    }
}
