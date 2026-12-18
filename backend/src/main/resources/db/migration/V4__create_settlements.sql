-- Repayments between members: "Bharat paid Asha ₹100".
--
-- A table of its own rather than a special kind of expense. An expense is money spent on
-- something; a settlement is a debt repaid. Mixing them would count repayments as spending.
-- Settlements are never edited (a wrong one is deleted and recorded again), so unlike
-- expenses there is no version column. They are soft-deleted for the same reason expenses are.

CREATE TABLE settlements
(
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    group_id     BIGINT      NOT NULL,
    from_user    BIGINT      NOT NULL,
    to_user      BIGINT      NOT NULL,
    amount_paise BIGINT      NOT NULL,
    created_by   BIGINT      NOT NULL,
    created_at   DATETIME(6) NOT NULL,
    deleted_at   DATETIME(6) NULL,
    PRIMARY KEY (id),
    -- The list (newest first, keyset cursor) and the balance sums both read by group.
    KEY idx_settlements_group_created (group_id, created_at, id),
    CONSTRAINT fk_settlements_group FOREIGN KEY (group_id) REFERENCES user_groups (id) ON DELETE CASCADE,
    CONSTRAINT fk_settlements_from FOREIGN KEY (from_user) REFERENCES users (id),
    CONSTRAINT fk_settlements_to FOREIGN KEY (to_user) REFERENCES users (id),
    CONSTRAINT fk_settlements_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT ck_settlements_amount_positive CHECK (amount_paise > 0),
    CONSTRAINT ck_settlements_not_to_self CHECK (from_user <> to_user)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;
