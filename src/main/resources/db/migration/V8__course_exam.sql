-- Module 08 (phan 2) - kiem tra giua ky/cuoi ky co chong gian lan: gio lam bai server tinh,
-- ngan hang cau hoi rut ngau nhien + xao dap an rieng tung luot, log hanh vi kha nghi.
CREATE TABLE course_exams (
    id BIGSERIAL PRIMARY KEY,
    uuid UUID NOT NULL UNIQUE,
    course_id BIGINT NOT NULL REFERENCES courses(id),
    type VARCHAR(20) NOT NULL,
    title VARCHAR(200) NOT NULL,
    time_limit_minutes INT NOT NULL,
    passing_score_percent INT NOT NULL DEFAULT 70,
    max_attempts INT NOT NULL DEFAULT 2,
    questions_per_attempt INT NOT NULL,
    created_at TIMESTAMP NOT NULL,
    UNIQUE (course_id, type)
);
CREATE INDEX idx_course_exams_uuid ON course_exams(uuid);
CREATE INDEX idx_course_exams_course_id ON course_exams(course_id);

CREATE TABLE exam_question_bank (
    id BIGSERIAL PRIMARY KEY,
    exam_id BIGINT NOT NULL REFERENCES course_exams(id) ON DELETE CASCADE,
    question_text TEXT NOT NULL,
    options JSONB NOT NULL,
    correct_option_index INT NOT NULL
);
CREATE INDEX idx_exam_question_bank_exam_id ON exam_question_bank(exam_id);

CREATE TABLE exam_attempts (
    id BIGSERIAL PRIMARY KEY,
    uuid UUID NOT NULL UNIQUE,
    exam_id BIGINT NOT NULL REFERENCES course_exams(id),
    user_id BIGINT NOT NULL REFERENCES users(id),
    status VARCHAR(20) NOT NULL,
    started_at TIMESTAMP NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    submitted_at TIMESTAMP,
    score_percent INT,
    passed BOOLEAN,
    tab_hidden_count INT NOT NULL DEFAULT 0,
    fullscreen_exit_count INT NOT NULL DEFAULT 0
);
CREATE INDEX idx_exam_attempts_uuid ON exam_attempts(uuid);
CREATE INDEX idx_exam_attempts_exam_user ON exam_attempts(exam_id, user_id);
CREATE INDEX idx_exam_attempts_status_expires ON exam_attempts(status, expires_at);

CREATE TABLE exam_attempt_questions (
    id BIGSERIAL PRIMARY KEY,
    attempt_id BIGINT NOT NULL REFERENCES exam_attempts(id) ON DELETE CASCADE,
    question_id BIGINT NOT NULL REFERENCES exam_question_bank(id),
    shuffled_option_order JSONB NOT NULL,
    selected_option_index INT,
    order_index INT NOT NULL
);
CREATE INDEX idx_exam_attempt_questions_attempt_id ON exam_attempt_questions(attempt_id);

CREATE TABLE exam_proctor_events (
    id BIGSERIAL PRIMARY KEY,
    attempt_id BIGINT NOT NULL REFERENCES exam_attempts(id) ON DELETE CASCADE,
    event_type VARCHAR(20) NOT NULL,
    occurred_at TIMESTAMP NOT NULL
);
CREATE INDEX idx_exam_proctor_events_attempt_id ON exam_proctor_events(attempt_id);
