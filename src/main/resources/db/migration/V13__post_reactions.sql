-- Module 05 mo rong: reaction kieu Facebook (6 loai) cho ca post va comment. Tach 2 bang rieng
-- (khong dung 1 bang polymorphic voi FK nullable) de khop voi quy uoc hien co cua du an - moi domain
-- 1 bang/entity cu the. UNIQUE(user_id, post_id/comment_id) la thu bat buoc "moi nguoi chi 1 reaction
-- tren 1 muc tieu" o tang DB, khong chi o tang service.
CREATE TABLE post_reactions (
    id BIGSERIAL PRIMARY KEY,
    uuid UUID NOT NULL UNIQUE,
    post_id BIGINT NOT NULL REFERENCES course_posts(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id),
    reaction_type VARCHAR(10) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uq_post_reactions_user_post UNIQUE (user_id, post_id)
);
CREATE INDEX idx_post_reactions_post_id ON post_reactions(post_id);

CREATE TABLE comment_reactions (
    id BIGSERIAL PRIMARY KEY,
    uuid UUID NOT NULL UNIQUE,
    comment_id BIGINT NOT NULL REFERENCES post_comments(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id),
    reaction_type VARCHAR(10) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uq_comment_reactions_user_comment UNIQUE (user_id, comment_id)
);
CREATE INDEX idx_comment_reactions_comment_id ON comment_reactions(comment_id);
