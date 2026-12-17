package com.splitter.infrastructure.persistence.invite;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

interface InviteJpaRepository extends JpaRepository<InviteEntity, Long> {

    Optional<InviteEntity> findByGroupId(long groupId);

    Optional<InviteEntity> findByTokenHash(String tokenHash);

    void deleteByGroupId(long groupId);
}
