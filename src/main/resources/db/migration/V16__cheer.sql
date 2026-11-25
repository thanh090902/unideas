-- Module cheer: giang vien bam 1 nut de co vu toan bo hoc vien da enroll trong 1 khoa hoc.
-- Luu 1 dong moi lan bam (audit, giong tinh than urgency_escalations) - MQ event chi mang id nay,
-- listener tu truy lai danh sach hoc vien tai thoi diem gui mail (xem CheerEmailListener).
CREATE TABLE course_cheers (
    id BIGSERIAL PRIMARY KEY,
    uuid UUID NOT NULL UNIQUE,
    course_id BIGINT NOT NULL REFERENCES courses(id),
    instructor_id BIGINT NOT NULL REFERENCES users(id),
    message VARCHAR(200) NOT NULL,
    created_at TIMESTAMP NOT NULL
);

-- Cheer la thong bao gan voi 1 khoa hoc, khong gan voi 1 bai thao luan cu the nao - noi long rang
-- buoc NOT NULL ban dau cua post_id (dat luc notifications chi phuc vu NEW_POST/NEW_COMMENT).
ALTER TABLE notifications ALTER COLUMN post_id DROP NOT NULL;

