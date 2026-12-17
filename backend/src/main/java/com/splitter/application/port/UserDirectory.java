package com.splitter.application.port;

import com.splitter.domain.UserId;
import com.splitter.domain.user.User;

import java.util.Collection;
import java.util.List;

/**
 * Looks users up by id, for showing who is in a group.
 *
 * <p>A separate, one-method interface rather than another method on {@code UserRepository}:
 * the thing that renders a member list has no business creating or updating users.
 */
public interface UserDirectory {

    /** The users with these ids. Ids with no user are simply absent from the result. */
    List<User> findAllByIds(Collection<UserId> ids);
}
