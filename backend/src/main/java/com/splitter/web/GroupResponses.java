package com.splitter.web;

import com.splitter.domain.group.Group;

import java.time.Instant;
import java.util.List;

/** The shapes the API returns for groups. Kept together so the whole contract reads at once. */
final class GroupResponses {

    private GroupResponses() {
    }

    /** One group in a list: enough to show a row, without loading everybody's profile. */
    record GroupSummaryResponse(long id, String name, long createdBy, int memberCount) {

        static GroupSummaryResponse of(Group group) {
            return new GroupSummaryResponse(
                    group.id().value(), group.name().value(), group.createdBy().value(), group.memberCount());
        }
    }

    /** One group in full, with who is in it. */
    record GroupResponse(long id, String name, long createdBy, List<MemberResponse> members) {
    }

    record MemberResponse(long id, String name, String email, String avatarUrl, Instant joinedAt) {
    }

    /** The token for a freshly issued invite link. The client builds the URL around it. */
    record InviteLinkResponse(String token) {
    }

    /** What a visitor holding a link is shown before signing in. */
    record InvitePreviewResponse(String groupName, int memberCount) {
    }
}
