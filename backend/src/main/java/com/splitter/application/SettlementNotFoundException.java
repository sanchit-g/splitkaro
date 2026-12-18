package com.splitter.application;

import com.splitter.domain.GroupId;
import com.splitter.domain.SettlementId;

/** No live settlement with that id in that group. */
public class SettlementNotFoundException extends RuntimeException {

    public SettlementNotFoundException(GroupId group, SettlementId id) {
        super("No " + id + " in " + group);
    }
}
