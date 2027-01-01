ALTER TABLE post
    ADD COLUMN published_at DATETIME(6) NULL;

-- Bài đang đăng: lấy ngày tạo làm ngày đăng (không có dữ liệu chính xác hơn)
UPDATE post
SET published_at = created_at
WHERE status = 'PUBLISHED';

ALTER TABLE post
    ADD INDEX idx_post_status_published_at (status, published_at),
    ADD INDEX idx_post_category_status_published_at (category_id, status, published_at);
