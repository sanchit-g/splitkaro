package com.splitter.domain.activity;

/**
 * The kinds of thing a feed can say happened. One per {@link ActivityDetails} record.
 *
 * <p>Invite links being issued or revoked are deliberately absent: that is security
 * plumbing, not the group's history.
 */
public enum ActivityType {
    GROUP_CREATED,
    GROUP_RENAMED,
    MEMBER_JOINED,
    MEMBER_LEFT,
    MEMBER_REMOVED,
    EXPENSE_ADDED,
    EXPENSE_UPDATED,
    EXPENSE_DELETED,
    SETTLEMENT_RECORDED,
    SETTLEMENT_DELETED
}
