CREATE TABLE permission (
    name        VARCHAR(255) NOT NULL,
    description VARCHAR(255),
    PRIMARY KEY (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE role (
    name        VARCHAR(255) NOT NULL,
    description VARCHAR(255),
    PRIMARY KEY (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE role_permissions (
    role_name        VARCHAR(255) NOT NULL,
    permissions_name VARCHAR(255) NOT NULL,
    PRIMARY KEY (role_name, permissions_name),
    CONSTRAINT fk_role_permissions_role       FOREIGN KEY (role_name)        REFERENCES role (name),
    CONSTRAINT fk_role_permissions_permission FOREIGN KEY (permissions_name) REFERENCES permission (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ---------- Người dùng ----------

CREATE TABLE user (
    id             VARCHAR(255) NOT NULL,
    created_at     DATETIME(6),
    updated_at     DATETIME(6),
    username       VARCHAR(255) COLLATE utf8mb4_unicode_ci,
    password       VARCHAR(255),
    email          VARCHAR(255) NOT NULL,
    first_name     VARCHAR(255),
    last_name      VARCHAR(255),
    bio            TEXT,
    avatar_url     VARCHAR(255),
    dob            DATE,
    email_verified BIT(1)       NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_user_username UNIQUE (username),
    CONSTRAINT uk_user_email    UNIQUE (email)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE user_roles (
    user_id    VARCHAR(255) NOT NULL,
    roles_name VARCHAR(255) NOT NULL,
    PRIMARY KEY (user_id, roles_name),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id)    REFERENCES user (id),
    CONSTRAINT fk_user_roles_role FOREIGN KEY (roles_name) REFERENCES role (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ---------- Nội dung blog ----------

CREATE TABLE categories (
    id          VARCHAR(255) NOT NULL,
    created_at  DATETIME(6),
    updated_at  DATETIME(6),
    name        VARCHAR(255) NOT NULL,
    slug        VARCHAR(255) NOT NULL,
    description TEXT,
    PRIMARY KEY (id),
    CONSTRAINT uk_categories_name UNIQUE (name),
    CONSTRAINT idx_category_slug  UNIQUE (slug)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE tags (
    id         VARCHAR(255) NOT NULL,
    created_at DATETIME(6),
    updated_at DATETIME(6),
    name       VARCHAR(255) NOT NULL,
    slug       VARCHAR(255) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_tags_name UNIQUE (name),
    CONSTRAINT idx_tag_slug UNIQUE (slug)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE post (
    id            VARCHAR(255)                   NOT NULL,
    created_at    DATETIME(6),
    updated_at    DATETIME(6),
    title         VARCHAR(255)                   NOT NULL,
    slug          VARCHAR(255)                   NOT NULL,
    excerpt       TEXT,
    content       LONGTEXT                       NOT NULL,
    thumbnail_url VARCHAR(255),
    status        ENUM ('DRAFT', 'PUBLISHED')    NOT NULL,
    view_count    BIGINT                         NOT NULL,
    reading_time  INT                            NOT NULL,
    author_id     VARCHAR(255)                   NOT NULL,
    category_id   VARCHAR(255),
    PRIMARY KEY (id),
    CONSTRAINT uk_post_slug     UNIQUE (slug),
    CONSTRAINT fk_post_author   FOREIGN KEY (author_id)   REFERENCES user (id),
    CONSTRAINT fk_post_category FOREIGN KEY (category_id) REFERENCES categories (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE post_tags (
    post_id VARCHAR(255) NOT NULL,
    tag_id  VARCHAR(255) NOT NULL,
    PRIMARY KEY (post_id, tag_id),
    INDEX idx_post_tags_post_id (post_id),
    INDEX idx_post_tags_tag_id (tag_id),
    CONSTRAINT fk_post_tags_post FOREIGN KEY (post_id) REFERENCES post (id),
    CONSTRAINT fk_post_tags_tag  FOREIGN KEY (tag_id)  REFERENCES tags (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE comments (
    id         VARCHAR(255) NOT NULL,
    created_at DATETIME(6),
    updated_at DATETIME(6),
    content    TEXT         NOT NULL,
    deleted    BIT(1)       NOT NULL,
    post_id    VARCHAR(255) NOT NULL,
    author_id  VARCHAR(255) NOT NULL,
    parent_id  VARCHAR(255),
    PRIMARY KEY (id),
    INDEX idx_comment_post_id (post_id),
    INDEX idx_comment_author_id (author_id),
    INDEX idx_comment_parent_id (parent_id),
    CONSTRAINT fk_comments_post   FOREIGN KEY (post_id)   REFERENCES post (id),
    CONSTRAINT fk_comments_author FOREIGN KEY (author_id) REFERENCES user (id),
    CONSTRAINT fk_comments_parent FOREIGN KEY (parent_id) REFERENCES comments (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE post_likes (
    id         VARCHAR(255) NOT NULL,
    created_at DATETIME(6),
    post_id    VARCHAR(255) NOT NULL,
    user_id    VARCHAR(255) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_post_like_post_id (post_id),
    INDEX idx_post_like_user_id (user_id),
    CONSTRAINT uk_post_like_user_post UNIQUE (user_id, post_id),
    CONSTRAINT fk_post_likes_post FOREIGN KEY (post_id) REFERENCES post (id),
    CONSTRAINT fk_post_likes_user FOREIGN KEY (user_id) REFERENCES user (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ---------- Xác thực ----------

CREATE TABLE email_verification_tokens (
    id         VARCHAR(255) NOT NULL,
    token      VARCHAR(255) NOT NULL,
    user_id    VARCHAR(255) NOT NULL,
    expires_at DATETIME(6)  NOT NULL,
    created_at DATETIME(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_evt_token   UNIQUE (token),
    CONSTRAINT uk_evt_user_id UNIQUE (user_id),
    CONSTRAINT fk_evt_user    FOREIGN KEY (user_id) REFERENCES user (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE invalidated_token (
    id          VARCHAR(255) NOT NULL,
    expiry_time DATETIME(6),
    PRIMARY KEY (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
