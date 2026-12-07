package com.splitter.domain.split;

import com.splitter.domain.Money;

import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Picks the strategy for a split type and runs it.
 *
 * <p>The strategies are supplied rather than chosen here, so a new split type means a new
 * {@link SplitStrategy} and one line in whatever composes them — never a change to this
 * class or a {@code switch} that has to be kept in step.
 */
public final class SplitCalculator {

    private final Map<SplitType, SplitStrategy> strategiesByType;

    public SplitCalculator(Collection<SplitStrategy> strategies) {
        Objects.requireNonNull(strategies, "strategies must not be null");
        if (strategies.isEmpty()) {
            throw new IllegalArgumentException("At least one split strategy is required");
        }

        Map<SplitType, SplitStrategy> byType = new EnumMap<>(SplitType.class);
        for (SplitStrategy strategy : strategies) {
            Objects.requireNonNull(strategy, "strategies must not contain null");
            SplitStrategy existing = byType.put(strategy.type(), strategy);
            if (existing != null) {
                throw new IllegalArgumentException(
                        "Two strategies handle %s: %s and %s".formatted(strategy.type(),
                                existing.getClass().getSimpleName(), strategy.getClass().getSimpleName()));
            }
        }
        this.strategiesByType = Map.copyOf(byType);
    }

    /** The four strategies the app ships with. */
    public static SplitCalculator withDefaults() {
        return new SplitCalculator(List.of(
                new EqualSplitStrategy(),
                new ExactSplitStrategy(),
                new PercentageSplitStrategy(),
                new SharesSplitStrategy()));
    }

    /**
     * @throws IllegalArgumentException if no strategy handles {@code type}, or the inputs
     *                                  break that strategy's contract
     */
    public List<Share> calculate(SplitType type, Money total, List<SplitInput> inputs) {
        Objects.requireNonNull(type, "split type must not be null");
        SplitStrategy strategy = strategiesByType.get(type);
        if (strategy == null) {
            throw new IllegalArgumentException("No strategy handles a %s split".formatted(type));
        }
        return strategy.split(total, inputs);
    }

    public Set<SplitType> supportedTypes() {
        return strategiesByType.keySet();
    }
}
