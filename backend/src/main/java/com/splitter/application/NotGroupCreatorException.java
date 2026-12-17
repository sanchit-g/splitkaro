package com.splitter.application;

import com.splitter.domain.GroupId;

/** The caller is in the group but is not the one who created it, so may not do this. */
public class NotGroupCreatorException extends RuntimeException {

    public NotGroupCreatorException(GroupId id) {
        super("Only the creator of " + id + " can do this");
    }
}
