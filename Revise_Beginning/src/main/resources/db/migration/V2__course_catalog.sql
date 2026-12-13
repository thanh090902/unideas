-- V2: danh muc & khoa hoc (categories, courses, course_videos, enrollments, video_progress)

CREATE TABLE categories (
    id      BIGSERIAL PRIMARY KEY,
    name    VARCHAR(100) NOT NULL UNIQUE
);

CREATE TABLE courses (
    id                              BIGSERIAL PRIMARY KEY,
    uuid                            UUID NOT NULL UNIQUE,
    title                           VARCHAR(200) NOT NULL,
    slug                            VARCHAR(220) NOT NULL UNIQUE,
    description                     TEXT,
    thumbnail_url                   VARCHAR(500),
    category_id                     BIGINT REFERENCES categories (id),
    instructor_id                   BIGINT NOT NULL REFERENCES users (id),
    status                          VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    price                           NUMERIC(10, 2) NOT NULL DEFAULT 0.00,
    currency                        VARCHAR(3) NOT NULL DEFAULT 'USD',
    is_free                         BOOLEAN NOT NULL DEFAULT TRUE,
    completion_threshold_percent    INT NOT NULL DEFAULT 90,
    created_at                      TIMESTAMP NOT NULL,
    updated_at                      TIMESTAMP NOT NULL
);

CREATE INDEX idx_courses_uuid ON courses (uuid);
CREATE INDEX idx_courses_slug ON courses (slug);
CREATE INDEX idx_courses_status ON courses (status);
CREATE INDEX idx_courses_category_id ON courses (category_id);
CREATE INDEX idx_courses_instructor_id ON courses (instructor_id);

CREATE TABLE course_videos (
    id                  BIGSERIAL PRIMARY KEY,
    course_id           BIGINT NOT NULL REFERENCES courses (id),
    title               VARCHAR(200) NOT NULL,
    s3_key              VARCHAR(500),
    duration_seconds    INT,
    order_index         INT NOT NULL,
    upload_status       VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at          TIMESTAMP NOT NULL
);

CREATE INDEX idx_course_videos_course_id ON course_videos (course_id);

CREATE TABLE enrollments (
    id                  BIGSERIAL PRIMARY KEY,
    user_id             BIGINT NOT NULL REFERENCES users (id),
    course_id           BIGINT NOT NULL REFERENCES courses (id),
    -- FK toi order_items se duoc them o V3 (bang order_items chua ton tai luc nay);
    -- null nghia la ghi danh khoa free, khong qua Order.
    order_item_id       BIGINT,
    enrolled_at         TIMESTAMP NOT NULL,
    progress_percent    INT NOT NULL DEFAULT 0,
    completed_at        TIMESTAMP,
    CONSTRAINT uq_enrollments_user_course UNIQUE (user_id, course_id)
);

CREATE INDEX idx_enrollments_user_id ON enrollments (user_id);
CREATE INDEX idx_enrollments_course_id ON enrollments (course_id);

CREATE TABLE video_progress (
    id                  BIGSERIAL PRIMARY KEY,
    enrollment_id       BIGINT NOT NULL REFERENCES enrollments (id),
    video_id            BIGINT NOT NULL REFERENCES course_videos (id),
    watched_seconds     INT NOT NULL DEFAULT 0,
    completed           BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_video_progress_enrollment_video UNIQUE (enrollment_id, video_id)
);

CREATE INDEX idx_video_progress_enrollment_id ON video_progress (enrollment_id);
