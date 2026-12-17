package com.splitter.application;

import com.splitter.domain.GroupId;

/**
 * The creator cannot be taken out of their own group, by themselves or by anyone else.
 * A group with no creator would have nobody entitled to rename it.
 */
public class CannotRemoveCreatorException extends RuntimeException {

    public CannotRemoveCreatorException(GroupId id) {
        super("The creator cannot be removed from " + id);
    }
}
