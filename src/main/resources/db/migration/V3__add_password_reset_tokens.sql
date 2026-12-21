CREATE TABLE password_reset_tokens (
    id         VARCHAR(255) NOT NULL,
    token_hash VARCHAR(64)  NOT NULL,
    user_id    VARCHAR(255) NOT NULL,
    expires_at DATETIME(6)  NOT NULL,
    created_at DATETIME(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_prt_token_hash UNIQUE (token_hash),
    CONSTRAINT uk_prt_user_id    UNIQUE (user_id),
    CONSTRAINT fk_prt_user       FOREIGN KEY (user_id) REFERENCES user (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
