package com.splitter.application;

import com.splitter.application.port.GroupRepository;
import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import com.splitter.domain.group.Group;
import com.splitter.domain.group.GroupName;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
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
    private final Clock clock;

    GroupService(GroupRepository groups, Clock clock) {
        this.groups = groups;
        this.clock = clock;
    }

    @Transactional
    public Group create(UserId creator, GroupName name) {
        return groups.create(name, creator, clock.instant());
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

    @Transactional
    public Group rename(GroupId id, UserId caller, GroupName newName) {
        Group group = get(id, caller);
        if (!group.createdBy().equals(caller)) {
            throw new NotGroupCreatorException(id);
        }
        return groups.save(group.withName(newName));
    }
}
