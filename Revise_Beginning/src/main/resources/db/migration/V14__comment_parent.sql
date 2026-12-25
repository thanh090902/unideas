-- Module 05 mo rong: reply 1 cap kieu Facebook. "Dung 1 cap" chi duoc ep o tang service
-- (PostCommentServiceImpl.create() tu choi reply vao 1 comment da co parent_comment_id) - khong
-- co check rang buoc nay o DB vi post_comments chi co 1 duong ghi duy nhat (service noi tren).
ALTER TABLE post_comments ADD COLUMN parent_comment_id BIGINT REFERENCES post_comments(id) ON DELETE CASCADE;
CREATE INDEX idx_post_comments_parent_comment_id ON post_comments(parent_comment_id);
