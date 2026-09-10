-- Module 04 - lien ket vi MetaMask (SIWE). Tao ca bang certificates ngay o day (khop nhom migration
-- theo dung ke hoach Ngay 11-12) du entity/service Java cho certificates se lam o Ngay 13-15 -
-- Hibernate ddl-auto=validate khong bao loi voi bang chua co entity tuong ung.
CREATE TABLE wallets (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE REFERENCES users(id),
    address VARCHAR(42) NOT NULL UNIQUE,
    nonce VARCHAR(64),
    nonce_expires_at TIMESTAMP,
    verified_at TIMESTAMP
);
CREATE INDEX idx_wallets_address ON wallets(address);

CREATE TABLE certificates (
    id BIGSERIAL PRIMARY KEY,
    uuid UUID NOT NULL UNIQUE,
    user_id BIGINT NOT NULL REFERENCES users(id),
    course_id BIGINT NOT NULL REFERENCES courses(id),
    status VARCHAR(20) NOT NULL,
    wallet_address VARCHAR(42),
    token_id BIGINT,
    contract_address VARCHAR(42),
    chain_id INT,
    tx_hash VARCHAR(66),
    metadata_uri VARCHAR(500),
    minted_at TIMESTAMP,
    UNIQUE (user_id, course_id)
);
CREATE INDEX idx_certificates_uuid ON certificates(uuid);
CREATE INDEX idx_certificates_user_course ON certificates(user_id, course_id);
