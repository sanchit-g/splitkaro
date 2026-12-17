package com.splitter.application;

import com.splitter.domain.GroupId;
import com.splitter.domain.invite.InviteToken;

/**
 * A freshly issued invitation, with the token in the clear.
 *
 * <p>This is the only moment the token exists outside a link: only its hash is stored, so it
 * cannot be read back afterwards. Issuing a new one replaces whatever the group had.
 */
public record InviteLink(GroupId group, InviteToken token) {
}
