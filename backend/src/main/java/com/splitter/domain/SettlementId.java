package com.splitter.domain;

/** Identifies a recorded settlement. A wrapper so it can never be confused with another id. */
public record SettlementId(long value) {

    public SettlementId {
        if (value <= 0) {
            throw new IllegalArgumentException("Settlement id must be positive, but was " + value);
        }
    }

    public static SettlementId of(long value) {
        return new SettlementId(value);
    }

    @Override
    public String toString() {
        return "settlement#" + value;
    }
}
