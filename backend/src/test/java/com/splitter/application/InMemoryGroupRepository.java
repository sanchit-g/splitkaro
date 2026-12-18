package com.splitter.application;

import com.splitter.application.port.GroupRepository;
import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import com.splitter.domain.group.Group;
import com.splitter.domain.group.GroupName;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** A working stand-in for the real repository, so the tests can say what should happen. */
class InMemoryGroupRepository implements GroupRepository {

    private final Map<Long, Group> groupsById = new LinkedHashMap<>();
    private final List<GroupId> locked = new ArrayList<>();
    private long nextId = 1;

    @Override
    public Optional<Group> findByIdForMember(GroupId id, UserId member) {
        return findByIdRegardlessOfMembership(id).filter(group -> group.isMember(member));
    }

    /** No real lock in memory; records the call so a test can assert the lock was taken. */
    @Override
    public Optional<Group> lockForMember(GroupId id, UserId member) {
        locked.add(id);
        return findByIdForMember(id, member);
    }

    List<GroupId> lockedGroups() {
        return List.copyOf(locked);
    }

    @Override
    public Optional<Group> findByIdRegardlessOfMembership(GroupId id) {
        return Optional.ofNullable(groupsById.get(id.value()));
    }

    @Override
    public List<Group> findAllForMember(UserId member) {
        List<Group> found = new ArrayList<>();
        for (Group group : groupsById.values()) {
            if (group.isMember(member)) {
                found.add(group);
            }
        }
        return List.copyOf(found);
    }

    @Override
    public Group create(GroupName name, UserId creator, Instant at) {
        Group group = Group.createdBy(GroupId.of(nextId++), name, creator, at);
        groupsById.put(group.id().value(), group);
        return group;
    }

    @Override
    public Group save(Group group) {
        if (!groupsById.containsKey(group.id().value())) {
            throw new IllegalStateException("No group with id " + group.id());
        }
        groupsById.put(group.id().value(), group);
        return group;
    }

    int size() {
        return groupsById.size();
    }
}
