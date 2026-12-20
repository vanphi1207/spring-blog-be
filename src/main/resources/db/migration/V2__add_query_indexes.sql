
ALTER TABLE post
    ADD INDEX idx_post_status_created_at (status, created_at),
    ADD INDEX idx_post_author_status_created_at (author_id, status, created_at),
    ADD INDEX idx_post_category_status_created_at (category_id, status, created_at);

ALTER TABLE comments
    ADD INDEX idx_comment_post_parent_deleted_created (post_id, parent_id, deleted, created_at),
    ADD INDEX idx_comment_parent_deleted_created (parent_id, deleted, created_at),
    DROP INDEX idx_comment_post_id,
    DROP INDEX idx_comment_parent_id;

ALTER TABLE invalidated_token
    ADD INDEX idx_invalidated_token_expiry_time (expiry_time);
