-- Expenses and how each one is divided.
--
-- Amounts are BIGINT paise, matching the Money value object: never DECIMAL rupees, never
-- floating point. Rows are soft-deleted, because this is money history: a deleted expense
-- stops counting but is still there to explain where a balance came from.

CREATE TABLE expenses
(
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    -- A plain id rather than a mapped relationship in code: an expense refers to its group,
    -- it does not load it.
    group_id     BIGINT       NOT NULL,
    description  VARCHAR(200) NOT NULL,
    amount_paise BIGINT       NOT NULL,
    paid_by      BIGINT       NOT NULL,
    split_type   VARCHAR(16)  NOT NULL,
    created_by   BIGINT       NOT NULL,
    created_at   DATETIME(6)  NOT NULL,
    updated_at   DATETIME(6)  NOT NULL,
    -- NULL while the expense counts. Set, never cleared, when it is deleted.
    deleted_at   DATETIME(6)  NULL,
    -- Optimistic lock: any member may edit, so an UPDATE carries the version it read and
    -- matches no row if someone else saved first.
    version      BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    -- The list query: one group, newest first, continuing from a (created_at, id) cursor.
    -- Also serves the foreign key on group_id.
    KEY idx_expenses_group_created (group_id, created_at, id),
    CONSTRAINT fk_expenses_group FOREIGN KEY (group_id) REFERENCES user_groups (id) ON DELETE CASCADE,
    CONSTRAINT fk_expenses_paid_by FOREIGN KEY (paid_by) REFERENCES users (id),
    CONSTRAINT fk_expenses_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT ck_expenses_amount_positive CHECK (amount_paise > 0)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;

-- One row per participant. Both what they entered and what it came to are kept: the share
-- is the ledger and is never recomputed; the input is what the person meant, for editing.
CREATE TABLE expense_shares
(
    expense_id  BIGINT        NOT NULL,
    user_id     BIGINT        NOT NULL,
    -- The order participants were entered in, which is the order the split allocated in.
    position    SMALLINT      NOT NULL,
    -- "40" for 40%, "600.00" for an exact amount, "2" for a weight; NULL for an equal split.
    -- Every accepted value has at most two decimal places, so this holds them exactly.
    input_value DECIMAL(19, 2) NULL,
    share_paise BIGINT        NOT NULL,
    -- A person appears once per expense, enforced by the database.
    PRIMARY KEY (expense_id, user_id),
    -- Phase 5: everything one person owes or is owed, across a group's expenses.
    KEY idx_expense_shares_user (user_id),
    CONSTRAINT fk_expense_shares_expense FOREIGN KEY (expense_id) REFERENCES expenses (id) ON DELETE CASCADE,
    CONSTRAINT fk_expense_shares_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_expense_shares_non_negative CHECK (share_paise >= 0)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;
