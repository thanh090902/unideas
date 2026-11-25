-- Kich hoat tai khoan qua email: dang ky bang password se bi khoa (users.active=false, cot da co
-- san tu truoc nhung chua dung toi) cho den khi bam link trong mail chua token nay (xem
-- AuthenticationServiceImpl.register()/verifyEmail()). Tai khoan cu (active=true mac dinh) khong
-- bi anh huong - chi dang ky moi tu gio tro di moi can buoc nay.
CREATE TABLE email_verification_tokens (
    id BIGSERIAL PRIMARY KEY,
    token UUID NOT NULL UNIQUE,
    user_id BIGINT NOT NULL REFERENCES users(id),
    expires_at TIMESTAMP NOT NULL,
    used_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL
);
