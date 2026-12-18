package com.splitter.infrastructure.persistence.settlement;

import com.splitter.application.PageCursor;
import com.splitter.application.port.SettlementRepository;
import com.splitter.domain.GroupId;
import com.splitter.domain.SettlementId;
import com.splitter.domain.UserId;
import com.splitter.domain.settlement.Payment;
import com.splitter.domain.settlement.Settlement;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Fulfils the application's {@link SettlementRepository} port with JPA. */
@Repository
class JpaSettlementRepository implements SettlementRepository {

    private final SettlementJpaRepository entities;

    JpaSettlementRepository(SettlementJpaRepository entities) {
        this.entities = entities;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Settlement> findInGroup(GroupId group, SettlementId id) {
        return entities.findLive(group.value(), id.value()).map(SettlementEntity::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Settlement> findPage(GroupId group, Optional<PageCursor> after, int limit) {
        List<SettlementEntity> found = after
                .map(cursor -> entities.olderThan(group.value(), cursor.createdAt(), cursor.id(), Limit.of(limit)))
                .orElseGet(() -> entities.newest(group.value(), Limit.of(limit)));
        return found.stream().map(SettlementEntity::toDomain).toList();
    }

    @Override
    @Transactional
    public Settlement create(GroupId group, Payment payment, UserId recordedBy, Instant at) {
        return entities.saveAndFlush(SettlementEntity.from(group, payment, recordedBy, at)).toDomain();
    }

    @Override
    @Transactional
    public void delete(Settlement settlement, Instant at) {
        SettlementEntity entity = entities.findLive(settlement.group().value(), settlement.id().value())
                .orElseThrow(() -> new IllegalStateException("No live settlement " + settlement.id()));
        entity.delete(at);
        entities.saveAndFlush(entity);
    }
}
