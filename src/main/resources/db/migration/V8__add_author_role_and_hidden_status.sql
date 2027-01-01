ALTER TABLE post
    MODIFY status ENUM ('DRAFT', 'PUBLISHED', 'HIDDEN') NOT NULL;

INSERT IGNORE INTO role (name, description)
VALUES ('AUTHOR', 'Author role');

-- Người đã có bài viết giữ được quyền viết
INSERT IGNORE INTO user_roles (user_id, roles_name)
SELECT DISTINCT author_id, 'AUTHOR'
FROM post;
