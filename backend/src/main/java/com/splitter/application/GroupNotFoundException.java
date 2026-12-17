package com.splitter.application;

import com.splitter.domain.GroupId;

/**
 * There is no such group <em>for this caller</em>.
 *
 * <p>Thrown both when the group does not exist and when the caller is not a member. From
 * outside, those two must be indistinguishable: a different answer for "exists but not
 * yours" would let anyone walk the id range and learn which groups are real.
 */
public class GroupNotFoundException extends RuntimeException {

    public GroupNotFoundException(GroupId id) {
        super("No group " + id + " is visible to this user");
    }
}
