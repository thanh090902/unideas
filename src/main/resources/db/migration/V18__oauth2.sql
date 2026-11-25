-- Dang nhap qua GitHub/Google: 1 user co the lien ket nhieu provider (khac wallet, gioi han 1 vi/user).
-- oauth_accounts: anh xa (provider, provider_user_id that tu provider) -> user cua Unideas.
CREATE TABLE oauth_accounts (
    id BIGSERIAL PRIMARY KEY,
    uuid UUID NOT NULL UNIQUE,
    user_id BIGINT NOT NULL REFERENCES users(id),
    provider VARCHAR(20) NOT NULL,
    provider_user_id VARCHAR(100) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    UNIQUE (provider, provider_user_id)
);

-- Ma trao doi 1 lan, song ngan (xem OAuth2ServiceImpl) - dung de dua JWT that tu backend (sau khi
-- redirect qua GitHub/Google roi quay ve) sang frontend ma KHONG dat JWT truc tiep tren URL.
CREATE TABLE oauth_exchange_codes (
    id BIGSERIAL PRIMARY KEY,
    code UUID NOT NULL UNIQUE,
    user_id BIGINT NOT NULL REFERENCES users(id),
    expires_at TIMESTAMP NOT NULL,
    used_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL
);
