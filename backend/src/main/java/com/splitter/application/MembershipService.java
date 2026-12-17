package com.splitter.application;

import com.splitter.application.port.GroupRepository;
import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import com.splitter.domain.group.Group;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Leaving a group, and being taken out of one.
 *
 * <p>Nothing here looks at what a member owes, because balances do not exist yet. When they
 * do, both methods gain the same guard: a member who is not square with the group cannot be
 * removed until they are.
 */
@Service
public class MembershipService {

    private final GroupRepository groups;

    MembershipService(GroupRepository groups) {
        this.groups = groups;
    }

    /** The caller takes themselves out of a group they are in. */
    @Transactional
    public void leave(GroupId id, UserId caller) {
        Group group = visibleTo(id, caller);
        if (group.createdBy().equals(caller)) {
            throw new CannotRemoveCreatorException(id);
        }
        groups.save(group.withoutMember(caller));
    }

    /** The creator takes somebody else out. */
    @Transactional
    public void remove(GroupId id, UserId caller, UserId member) {
        Group group = visibleTo(id, caller);
        if (!group.createdBy().equals(caller)) {
            throw new NotGroupCreatorException(id);
        }
        if (member.equals(group.createdBy())) {
            throw new CannotRemoveCreatorException(id);
        }
        if (!group.isMember(member)) {
            throw new NotAMemberException(id, member);
        }
        groups.save(group.withoutMember(member));
    }

    private Group visibleTo(GroupId id, UserId caller) {
        return groups.findByIdForMember(id, caller)
                .orElseThrow(() -> new GroupNotFoundException(id));
    }
}
