package com.splitter.web;

import com.splitter.application.port.UserDirectory;
import com.splitter.domain.UserId;
import com.splitter.domain.group.Group;
import com.splitter.domain.group.Membership;
import com.splitter.domain.user.User;
import com.splitter.web.GroupResponses.GroupResponse;
import com.splitter.web.GroupResponses.MemberResponse;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Turns a group into the shape the API returns.
 *
 * <p>A group knows its members by id; a screen needs their names. Joining the two is a
 * presentation job, so it lives here rather than in the services or in the domain.
 */
@Component
class GroupAssembler {

    private final UserDirectory users;

    GroupAssembler(UserDirectory users) {
        this.users = users;
    }

    GroupResponse toResponse(Group group) {
        List<UserId> memberIds = group.members().stream().map(Membership::user).toList();
        Map<UserId, User> profiles = users.findAllByIds(memberIds).stream()
                .collect(java.util.stream.Collectors.toMap(User::id, Function.identity()));

        List<MemberResponse> members = group.members().stream()
                .map(membership -> toMember(membership, profiles.get(membership.user())))
                .toList();

        return new GroupResponse(
                group.id().value(), group.name().value(), group.createdBy().value(), members);
    }

    private static MemberResponse toMember(Membership membership, User user) {
        if (user == null) {
            // A member whose user record has gone. Show the membership rather than fail the
            // whole response, so one bad row cannot hide a group from everybody in it.
            return new MemberResponse(membership.user().value(), "Unknown", null, null, membership.joinedAt());
        }
        return new MemberResponse(
                user.id().value(),
                user.profile().name(),
                user.profile().email(),
                user.profile().avatarUrl(),
                membership.joinedAt());
    }
}
