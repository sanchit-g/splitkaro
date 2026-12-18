package com.splitter.application.port;

import com.splitter.application.PageCursor;
import com.splitter.domain.GroupId;
import com.splitter.domain.SettlementId;
import com.splitter.domain.UserId;
import com.splitter.domain.settlement.Payment;
import com.splitter.domain.settlement.Settlement;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Storage for settlements. As with expenses, deleted ones are kept but never returned, and
 * every read is scoped to a group. There is no update: a settlement is never edited.
 */
public interface SettlementRepository {

    Optional<Settlement> findInGroup(GroupId group, SettlementId id);

    /** Up to {@code limit} live settlements, newest first, strictly after {@code after}. */
    List<Settlement> findPage(GroupId group, Optional<PageCursor> after, int limit);

    Settlement create(GroupId group, Payment payment, UserId recordedBy, Instant at);

    void delete(Settlement settlement, Instant at);
}
