package com.splitter.application;

import com.splitter.application.port.InviteRepository;
import com.splitter.domain.GroupId;
import com.splitter.domain.invite.Invite;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** A working stand-in for the real repository: one live invitation per group, as in the schema. */
class InMemoryInviteRepository implements InviteRepository {

    private final Map<Long, Invite> byGroup = new LinkedHashMap<>();

    @Override
    public Optional<Invite> findByGroup(GroupId group) {
        return Optional.ofNullable(byGroup.get(group.value()));
    }

    @Override
    public Optional<Invite> findByTokenHash(String tokenHash) {
        return byGroup.values().stream()
                .filter(invite -> invite.tokenHash().equals(tokenHash))
                .findFirst();
    }

    @Override
    public Invite replaceForGroup(Invite invite) {
        byGroup.put(invite.group().value(), invite);
        return invite;
    }

    @Override
    public void deleteForGroup(GroupId group) {
        byGroup.remove(group.value());
    }

    int size() {
        return byGroup.size();
    }
}
