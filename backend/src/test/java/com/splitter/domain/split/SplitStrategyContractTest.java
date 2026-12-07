package com.splitter.domain.split;

import com.splitter.domain.Money;
import com.splitter.domain.UserId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The {@link SplitStrategy} contract, checked against every implementation.
 *
 * <p>This is the Liskov guard: a caller holding a {@code SplitStrategy} must be able to rely
 * on these guarantees whichever implementation it actually has. Every strategy's test class
 * extends this, so a new strategy cannot be added without being held to the same promises.
 */
abstract class SplitStrategyContractTest {

    /** The strategy under test. */
    protected abstract SplitStrategy strategy();

    /** Inputs this strategy accepts for the given total and participants. */
    protected abstract List<SplitInput> validInputs(Money total, List<UserId> participants);

    protected static List<UserId> users(int count) {
        return IntStream.rangeClosed(1, count).mapToObj(UserId::of).toList();
    }

    private List<SplitInput> validInputsFor(long totalPaise, int participants) {
        return validInputs(Money.ofPaise(totalPaise), users(participants));
    }

    @Test
    void handlesExactlyOneSplitType() {
        assertThat(strategy().type()).isNotNull();
    }

    @Test
    void returnsOneShareForEachParticipantInOrder() {
        List<UserId> participants = users(4);
        Money total = Money.ofPaise(10000);

        List<Share> shares = strategy().split(total, validInputs(total, participants));

        assertThat(shares).extracting(Share::participant).containsExactlyElementsOf(participants);
    }

    @ParameterizedTest
    @CsvSource({
            "10000, 3", "1, 2", "7, 7", "100, 1", "99999, 5",
            "123457, 11", "250000, 3", "999999999, 13",
    })
    void sharesAlwaysAddUpToTheTotal(long totalPaise, int participants) {
        Money total = Money.ofPaise(totalPaise);

        List<Share> shares = strategy().split(total, validInputsFor(totalPaise, participants));

        Money allocated = shares.stream().map(Share::amount).reduce(Money.ZERO, Money::add);
        assertThat(allocated).isEqualTo(total);
    }

    @Test
    void rejectsAMissingTotal() {
        List<SplitInput> inputs = validInputsFor(10000, 2);

        assertThatThrownBy(() -> strategy().split(null, inputs))
                .isInstanceOf(NullPointerException.class);
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1, -10000})
    void rejectsATotalThatIsNotPositive(long totalPaise) {
        List<SplitInput> inputs = validInputsFor(10000, 2);

        assertThatThrownBy(() -> strategy().split(Money.ofPaise(totalPaise), inputs))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsMissingInputs() {
        Money total = Money.ofPaise(10000);

        assertThatThrownBy(() -> strategy().split(total, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void rejectsAnEmptyParticipantList() {
        Money total = Money.ofPaise(10000);

        assertThatThrownBy(() -> strategy().split(total, List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least one participant");
    }

    @Test
    void rejectsANullParticipant() {
        Money total = Money.ofPaise(10000);
        List<SplitInput> inputs = new ArrayList<>(validInputs(total, users(2)));
        inputs.set(1, null);

        assertThatThrownBy(() -> strategy().split(total, inputs))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsTheSameParticipantTwice() {
        Money total = Money.ofPaise(10000);
        List<SplitInput> valid = validInputs(total, users(2));
        List<SplitInput> duplicated = Arrays.asList(
                valid.getFirst(),
                new SplitInput(valid.getFirst().participant(), valid.get(1).value()));

        assertThatThrownBy(() -> strategy().split(total, duplicated))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("twice");
    }

    @Test
    void returnsAnUnmodifiableResult() {
        Money total = Money.ofPaise(10000);

        List<Share> shares = strategy().split(total, validInputs(total, users(2)));

        assertThatThrownBy(() -> shares.add(new Share(UserId.of(99), Money.ZERO)))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
