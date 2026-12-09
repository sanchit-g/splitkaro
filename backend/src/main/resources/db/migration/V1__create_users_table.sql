CREATE TABLE users
(
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    -- Identity comes from an external provider; `subject` is that provider's stable id
    -- for the person (Google's `sub`). Email is not the key: people change theirs.
    provider         VARCHAR(32)   NOT NULL,
    provider_subject VARCHAR(255)  NOT NULL,
    name             VARCHAR(255)  NOT NULL,
    email            VARCHAR(320)  NOT NULL,
    avatar_url       VARCHAR(1024) NULL,
    created_at       DATETIME(6)   NOT NULL,
    updated_at       DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_provider_subject (provider, provider_subject),
    KEY idx_users_email (email)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;
