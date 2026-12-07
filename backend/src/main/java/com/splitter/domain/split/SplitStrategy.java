package com.splitter.domain.split;

import com.splitter.domain.Money;

import java.util.List;

/**
 * Divides an expense between its participants.
 *
 * <p><strong>Every implementation must honour this contract</strong>, which
 * {@code SplitStrategyContractTest} checks:
 * <ol>
 *   <li>one {@link Share} per input, in the same order, for the same participants;</li>
 *   <li>the shares add up to <em>exactly</em> the total — never a paisa more or less;</li>
 *   <li>a total that is {@code null}, zero or negative is rejected;</li>
 *   <li>inputs that are {@code null}, empty, contain {@code null}, or name the same
 *       participant twice are rejected;</li>
 *   <li>invalid input is rejected with {@link IllegalArgumentException}; nothing is
 *       silently rounded, dropped or defaulted.</li>
 * </ol>
 *
 * <p>Extending {@link AbstractSplitStrategy} is the easiest way to satisfy points 1 to 4:
 * it validates the arguments, then checks the result before handing it back.
 */
public interface SplitStrategy {

    /** The split type this strategy handles. Each type has exactly one strategy. */
    SplitType type();

    /**
     * @throws IllegalArgumentException if the total or the inputs break the contract above
     */
    List<Share> split(Money total, List<SplitInput> inputs);
}
