package com.splitter.application.port;

import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import com.splitter.domain.group.Group;
import com.splitter.domain.group.GroupName;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Storage for groups, as the application needs it.
 *
 * <p>Reads are scoped to a member on purpose. {@link #findByIdForMember} is the method to
 * reach for: it returns nothing when the caller is not in the group, so an authorisation
 * check cannot be forgotten by writing one line too few. The unscoped read is named at
 * length precisely so that using it is a decision rather than an accident.
 */
public interface GroupRepository {

    /** The group, or empty when it does not exist <em>or</em> this user is not in it. */
    Optional<Group> findByIdForMember(GroupId id, UserId member);

    /**
     * As {@link #findByIdForMember}, but the group stays locked until the transaction ends.
     *
     * <p>Every operation that changes who is in a group <em>or</em> the money in it takes
     * this lock first, so those operations run one at a time per group. Without it, adding
     * an expense for Bharat and Bharat leaving can each check a state that is valid, both
     * commit, and leave Bharat outside the group still owing money (write skew).
     *
     * <p>It must be the first read in the transaction: the database's snapshot of the data
     * is taken at the first ordinary read, and a snapshot older than the lock would not see
     * what the previous holder committed.
     */
    Optional<Group> lockForMember(GroupId id, UserId member);

    /**
     * The group whoever is asking, member or not. Needed only when someone is about to
     * become a member, which is the one moment the scoped read cannot help.
     */
    Optional<Group> findByIdRegardlessOfMembership(GroupId id);

    List<Group> findAllForMember(UserId member);

    /** Stores a new group whose only member is its creator. */
    Group create(GroupName name, UserId creator, Instant at);

    /**
     * Persists a changed name and membership. The group must already exist.
     *
     * @throws com.splitter.application.AlreadyMemberException if someone being added was added
     *         by another transaction first; the current transaction can then only roll back
     */
    Group save(Group group);
}
