package com.splitter.domain.split;

/** How an expense is divided between its participants. */
public enum SplitType {

    /** Everyone pays the same; participant values are ignored. */
    EQUAL,

    /** Each participant's value is the exact amount in rupees they owe. */
    EXACT,

    /** Each participant's value is a percentage; the percentages must add up to 100. */
    PERCENTAGE,

    /** Each participant's value is a weight, e.g. 2:1:1. */
    SHARES
}
