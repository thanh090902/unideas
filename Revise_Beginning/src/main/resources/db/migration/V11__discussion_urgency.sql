-- Module 05 (Thao luan) + Module 06 (Phat hien khan cap + realtime + SLA).
CREATE TABLE course_posts (
    id BIGSERIAL PRIMARY KEY,
    uuid UUID NOT NULL UNIQUE,
    course_id BIGINT NOT NULL REFERENCES courses(id),
    author_id BIGINT NOT NULL REFERENCES users(id),
    content TEXT NOT NULL,
    status VARCHAR(20) NOT NULL,
    is_urgent BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL
);
CREATE INDEX idx_course_posts_uuid ON course_posts(uuid);
CREATE INDEX idx_course_posts_course_id ON course_posts(course_id);

CREATE TABLE post_comments (
    id BIGSERIAL PRIMARY KEY,
    uuid UUID NOT NULL UNIQUE,
    post_id BIGINT NOT NULL REFERENCES course_posts(id) ON DELETE CASCADE,
    author_id BIGINT NOT NULL REFERENCES users(id),
    content TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL
);
CREATE INDEX idx_post_comments_uuid ON post_comments(uuid);
CREATE INDEX idx_post_comments_post_id ON post_comments(post_id);

CREATE TABLE urgency_escalations (
    id BIGSERIAL PRIMARY KEY,
    uuid UUID NOT NULL UNIQUE,
    post_id BIGINT NOT NULL UNIQUE REFERENCES course_posts(id),
    instructor_id BIGINT NOT NULL REFERENCES users(id),
    notified_instructor_at TIMESTAMP NOT NULL,
    sla_minutes INT NOT NULL,
    acknowledged_at TIMESTAMP,
    acknowledged_by_id BIGINT REFERENCES users(id),
    escalated_email_sent_at TIMESTAMP
);
CREATE INDEX idx_urgency_escalations_uuid ON urgency_escalations(uuid);
CREATE INDEX idx_urgency_escalations_pending ON urgency_escalations(acknowledged_at, notified_instructor_at);
