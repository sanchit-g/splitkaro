package com.splitter.application;

import com.splitter.application.port.ActivityLog;
import com.splitter.application.port.GroupRepository;
import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import com.splitter.domain.activity.ActivityDetails.GroupCreated;
import com.splitter.domain.activity.ActivityDetails.GroupRenamed;
import com.splitter.domain.group.Group;
import com.splitter.domain.group.GroupName;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Creating, reading and renaming groups.
 *
 * <p>Every read goes through the member-scoped port, so "may this caller see it?" is answered
 * by the same call that fetches it rather than by a separate check somebody could forget.
 */
@Service
public class GroupService {

    private final GroupRepository groups;
    private final ActivityLog activity;
    private final Clock clock;

    GroupService(GroupRepository groups, ActivityLog activity, Clock clock) {
        this.groups = groups;
        this.activity = activity;
        this.clock = clock;
    }

    @Transactional
    public Group create(UserId creator, GroupName name) {
        Instant now = now();
        Group group = groups.create(name, creator, now);
        activity.append(group.id(), creator, new GroupCreated(group.name()), now);
        return group;
    }

    @Transactional(readOnly = true)
    public List<Group> listFor(UserId member) {
        return groups.findAllForMember(member);
    }

    @Transactional(readOnly = true)
    public Group get(GroupId id, UserId caller) {
        return groups.findByIdForMember(id, caller)
                .orElseThrow(() -> new GroupNotFoundException(id));
    }

    /**
     * Locked like every other write to a group, so two renames run one after the other and
     * each feed entry's "from" is the name the previous one left behind.
     */
    @Transactional
    public Group rename(GroupId id, UserId caller, GroupName newName) {
        Group group = groups.lockForMember(id, caller).orElseThrow(() -> new GroupNotFoundException(id));
        if (!group.createdBy().equals(caller)) {
            throw new NotGroupCreatorException(id);
        }
        if (group.name().equals(newName)) {
            return group;
        }
        Group renamed = groups.save(group.withName(newName));
        activity.append(id, caller, new GroupRenamed(group.name(), renamed.name()), now());
        return renamed;
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
