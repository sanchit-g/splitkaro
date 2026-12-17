package com.splitter.application;

import com.splitter.domain.group.GroupName;

/**
 * What somebody holding an invite link is told before they sign in: enough to recognise the
 * group they were invited to, and nothing else about it.
 */
public record InvitePreview(GroupName groupName, int memberCount) {
}
