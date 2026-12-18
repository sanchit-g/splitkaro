-- The group's history: one row per thing that happened, written in the same transaction
-- as the change it describes, never updated and never deleted.
--
-- Columns for what every entry has (group, actor, type, time); a JSON column for what
-- varies by type. The alternatives were a wide table of mostly-NULL columns that needs a
-- migration per new type, or a table per type that the feed would have to UNION ten ways.
--
-- details is a snapshot taken at the time ("Dinner, ₹300"), not a pointer to the current
-- row, so later edits cannot rewrite history. People are stored by id only; their names
-- are looked up when the feed is read, because showing someone's current name is right.

CREATE TABLE activity
(
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    group_id   BIGINT      NOT NULL,
    actor_id   BIGINT      NOT NULL,
    type       VARCHAR(32) NOT NULL,
    -- What the entry is about: an expense, a settlement or a removed member, by type.
    -- Deliberately no foreign key, since it points at a different table per type, and
    -- the feed never joins to it: everything it shows is in details.
    subject_id BIGINT      NULL,
    details    JSON        NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    -- Both feeds read through this: one group, or an IN list of groups, newest first.
    KEY idx_activity_group_created (group_id, created_at, id),
    CONSTRAINT fk_activity_group FOREIGN KEY (group_id) REFERENCES user_groups (id) ON DELETE CASCADE,
    CONSTRAINT fk_activity_actor FOREIGN KEY (actor_id) REFERENCES users (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;
