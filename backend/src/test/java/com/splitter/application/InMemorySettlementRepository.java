package com.splitter.application;

import com.splitter.application.port.SettlementRepository;
import com.splitter.domain.GroupId;
import com.splitter.domain.SettlementId;
import com.splitter.domain.UserId;
import com.splitter.domain.settlement.Payment;
import com.splitter.domain.settlement.Settlement;

import java.time.Instant;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** A working stand-in for the real repository, including soft delete. */
class InMemorySettlementRepository implements SettlementRepository {

    private static final Comparator<Settlement> NEWEST_FIRST = Comparator
            .comparing(Settlement::recordedAt).reversed()
            .thenComparing(settlement -> settlement.id().value(), Comparator.reverseOrder());

    private final Map<Long, Settlement> byId = new LinkedHashMap<>();
    private final Set<Long> deleted = new HashSet<>();
    private long nextId = 1;

    @Override
    public Optional<Settlement> findInGroup(GroupId group, SettlementId id) {
        return Optional.ofNullable(byId.get(id.value()))
                .filter(settlement -> settlement.group().equals(group))
                .filter(settlement -> !deleted.contains(id.value()));
    }

    @Override
    public List<Settlement> findPage(GroupId group, Optional<PageCursor> after, int limit) {
        return liveIn(group).stream()
                .filter(settlement -> after.map(cursor -> isOlderThan(settlement, cursor)).orElse(true))
                .sorted(NEWEST_FIRST)
                .limit(limit)
                .toList();
    }

    private static boolean isOlderThan(Settlement settlement, PageCursor cursor) {
        int byTime = settlement.recordedAt().compareTo(cursor.createdAt());
        return byTime < 0 || (byTime == 0 && settlement.id().value() < cursor.id());
    }

    @Override
    public Settlement create(GroupId group, Payment payment, UserId recordedBy, Instant at) {
        Settlement settlement = new Settlement(SettlementId.of(nextId++), group, payment, recordedBy, at);
        byId.put(settlement.id().value(), settlement);
        return settlement;
    }

    @Override
    public void delete(Settlement settlement, Instant at) {
        deleted.add(settlement.id().value());
    }

    List<Settlement> liveIn(GroupId group) {
        return byId.values().stream()
                .filter(settlement -> settlement.group().equals(group))
                .filter(settlement -> !deleted.contains(settlement.id().value()))
                .toList();
    }

    boolean isDeleted(SettlementId id) {
        return deleted.contains(id.value());
    }
}
