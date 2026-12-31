-- Collation mặc định không phân biệt dấu ("má" = "ma"). as_ci: phân biệt dấu, không phân biệt hoa thường
ALTER TABLE tags
    MODIFY name VARCHAR(255) COLLATE utf8mb4_0900_as_ci NOT NULL;

ALTER TABLE categories
    MODIFY name VARCHAR(255) COLLATE utf8mb4_0900_as_ci NOT NULL;
