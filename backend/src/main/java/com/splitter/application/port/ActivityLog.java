package com.splitter.application.port;

import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import com.splitter.domain.activity.Activity;
import com.splitter.domain.activity.ActivityDetails;

import java.time.Instant;

/**
 * Where services write down what they just did.
 *
 * <p>Contract: {@link #append} runs inside the caller's transaction and joins it. The entry
 * commits with the change it describes or not at all, so the feed can never mention
 * something that did not happen, nor miss something that did. That rules out writing it
 * after commit (lost if the process dies in between) and is why this is a direct call rather
 * than an event: with one consumer, an event would add indirection and nothing else.
 *
 * <p>Write-only, apart from what it returns. The services that log have no reason to read
 * the feed; {@link ActivityQueries} is the read side.
 */
public interface ActivityLog {

    Activity append(GroupId group, UserId actor, ActivityDetails details, Instant at);
}
