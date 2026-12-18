-- Module 08 (phan 1) - chan tua toi khi xem lan dau + quiz vui sau moi bai giang.
-- watched_seconds da la moc cao nhat da xac nhan hop le (xem V4 + CourseVideoServiceImpl.boundWatchedSeconds),
-- nen chi can them 1 co "da xem het lien tuc lan dau" - mo khoa tua tu do khi true, khong bao gio reset ve false.
ALTER TABLE video_progress ADD COLUMN first_pass_completed BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE lecture_quizzes (
    id BIGSERIAL PRIMARY KEY,
    video_id BIGINT NOT NULL UNIQUE REFERENCES course_videos(id),
    title VARCHAR(200) NOT NULL,
    created_at TIMESTAMP NOT NULL
);

CREATE TABLE lecture_quiz_questions (
    id BIGSERIAL PRIMARY KEY,
    quiz_id BIGINT NOT NULL REFERENCES lecture_quizzes(id) ON DELETE CASCADE,
    question_text TEXT NOT NULL,
    options JSONB NOT NULL,
    correct_option_index INT NOT NULL,
    order_index INT NOT NULL
);
CREATE INDEX idx_lecture_quiz_questions_quiz_id ON lecture_quiz_questions(quiz_id);

CREATE TABLE quiz_attempts (
    id BIGSERIAL PRIMARY KEY,
    quiz_id BIGINT NOT NULL REFERENCES lecture_quizzes(id),
    user_id BIGINT NOT NULL REFERENCES users(id),
    score_percent INT NOT NULL,
    completed_at TIMESTAMP NOT NULL
);
CREATE INDEX idx_quiz_attempts_quiz_user ON quiz_attempts(quiz_id, user_id);
