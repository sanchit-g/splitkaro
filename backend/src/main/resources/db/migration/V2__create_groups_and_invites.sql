-- Groups, their members, and the single live invite link per group.
--
-- `groups` is a reserved word in MySQL 8, so the table is user_groups.

CREATE TABLE user_groups
(
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    name       VARCHAR(100) NOT NULL,
    created_by BIGINT       NOT NULL,
    created_at DATETIME(6)  NOT NULL,
    updated_at DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_user_groups_created_by (created_by),
    CONSTRAINT fk_user_groups_creator FOREIGN KEY (created_by) REFERENCES users (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;

-- Membership is the unit of access: every read of a group is scoped through this table.
CREATE TABLE group_members
(
    group_id  BIGINT      NOT NULL,
    user_id   BIGINT      NOT NULL,
    joined_at DATETIME(6) NOT NULL,
    -- Composite key: a person is in a group once, enforced by the database rather than by
    -- remembering to check.
    PRIMARY KEY (group_id, user_id),
    -- Drives "my groups", which reads by user.
    KEY idx_group_members_user (user_id),
    CONSTRAINT fk_group_members_group FOREIGN KEY (group_id) REFERENCES user_groups (id) ON DELETE CASCADE,
    CONSTRAINT fk_group_members_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE group_invites
(
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    group_id   BIGINT      NOT NULL,
    -- The hex SHA-256 of the token in the link. The token itself is never stored, so this
    -- table is worthless to anyone who steals it.
    token_hash CHAR(64)    NOT NULL,
    created_by BIGINT      NOT NULL,
    created_at DATETIME(6) NOT NULL,
    -- NULL means the link lasts until somebody rotates it.
    expires_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_group_invites_token_hash (token_hash),
    -- One live link per group; rotating replaces the row.
    UNIQUE KEY uk_group_invites_group (group_id),
    CONSTRAINT fk_group_invites_group FOREIGN KEY (group_id) REFERENCES user_groups (id) ON DELETE CASCADE,
    CONSTRAINT fk_group_invites_creator FOREIGN KEY (created_by) REFERENCES users (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;
