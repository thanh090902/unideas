-- Module 05 mo rong: thong bao in-app (chuong) khi co bai/comment moi. Rieng voi urgency_escalations
-- (van giu nguyen, la noi theo doi SLA/acknowledge chinh thuc cho giang vien) - bang nay la lop
-- thong bao nhe, chung cho moi role, khong thay the urgency_escalations.
CREATE TABLE notifications (
    id BIGSERIAL PRIMARY KEY,
    uuid UUID NOT NULL UNIQUE,
    recipient_id BIGINT NOT NULL REFERENCES users(id),
    type VARCHAR(20) NOT NULL,                 -- NEW_POST | NEW_COMMENT
    course_id BIGINT NOT NULL REFERENCES courses(id),
    post_id BIGINT NOT NULL REFERENCES course_posts(id) ON DELETE CASCADE,
    triggered_by_id BIGINT NOT NULL REFERENCES users(id),
    preview_text VARCHAR(200) NOT NULL,
    is_urgent BOOLEAN NOT NULL DEFAULT FALSE,
    read_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL
);
CREATE INDEX idx_notifications_recipient_created ON notifications(recipient_id, created_at);
CREATE INDEX idx_notifications_recipient_unread ON notifications(recipient_id, read_at);
