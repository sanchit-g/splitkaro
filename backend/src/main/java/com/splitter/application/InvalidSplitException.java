package com.splitter.application;

/**
 * The amount and inputs cannot be split as asked: percentages that do not reach 100, exact
 * amounts that do not add up, a weight of zero.
 *
 * <p>A separate type from {@link IllegalArgumentException} so that its message can be shown
 * to the caller. Those messages describe only the numbers the caller sent, and without them
 * a person has no way to tell what to fix; other argument errors stay generic.
 */
public class InvalidSplitException extends RuntimeException {

    public InvalidSplitException(IllegalArgumentException cause) {
        super(cause.getMessage(), cause);
    }
}
