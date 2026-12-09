package com.splitter.domain.settlement;

import com.splitter.domain.Money;
import com.splitter.domain.UserId;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DebtSimplifierTest {

    private final DebtSimplifier simplifier = new DebtSimplifier();

    private static Balance owes(long user, long rupees) {
        return Balance.of(UserId.of(user), Money.ofRupees(String.valueOf(-rupees)));
    }

    private static Balance owed(long user, long rupees) {
        return Balance.of(UserId.of(user), Money.ofRupees(String.valueOf(rupees)));
    }

    private static Balance settled(long user) {
        return Balance.of(UserId.of(user), Money.ZERO);
    }

    /** Everyone's position after the payments are made; all zeroes means the group is square. */
    private static Map<UserId, Long> positionsAfter(List<Balance> balances, List<Payment> payments) {
        Map<UserId, Long> net = new HashMap<>();
        balances.forEach(balance -> net.merge(balance.user(), balance.net().paise(), Long::sum));
        payments.forEach(payment -> {
            net.merge(payment.from(), payment.amount().paise(), Long::sum);
            net.merge(payment.to(), -payment.amount().paise(), Long::sum);
        });
        return net;
    }

    @Nested
    class EverydayCases {

        @Test
        void suggestsNothingForAnEmptyGroup() {
            assertThat(simplifier.simplify(List.of())).isEmpty();
        }

        @Test
        void suggestsNothingWhenEveryoneIsSquare() {
            assertThat(simplifier.simplify(List.of(settled(1), settled(2), settled(3)))).isEmpty();
        }

        @Test
        void settlesASingleDebtDirectly() {
            List<Payment> payments = simplifier.simplify(List.of(owes(1, 500), owed(2, 500)));

            assertThat(payments).containsExactly(
                    new Payment(UserId.of(1), UserId.of(2), Money.ofRupees("500.00")));
        }

        @Test
        void collapsesAChainIntoOnePayment() {
            // Asha owes Bharat ₹500 and Bharat owes Chetan ₹500, so Bharat nets out.
            List<Payment> payments = simplifier.simplify(
                    List.of(owes(1, 500), settled(2), owed(3, 500)));

            assertThat(payments).containsExactly(
                    new Payment(UserId.of(1), UserId.of(3), Money.ofRupees("500.00")));
        }

        @Test
        void splitsOneCreditorBetweenTwoDebtors() {
            List<Payment> payments = simplifier.simplify(
                    List.of(owes(1, 300), owes(2, 200), owed(3, 500)));

            assertThat(payments).containsExactly(
                    new Payment(UserId.of(1), UserId.of(3), Money.ofRupees("300.00")),
                    new Payment(UserId.of(2), UserId.of(3), Money.ofRupees("200.00")));
        }

        @Test
        void splitsOneDebtorBetweenTwoCreditors() {
            List<Payment> payments = simplifier.simplify(
                    List.of(owed(1, 300), owed(2, 200), owes(3, 500)));

            assertThat(payments).containsExactly(
                    new Payment(UserId.of(3), UserId.of(1), Money.ofRupees("300.00")),
                    new Payment(UserId.of(3), UserId.of(2), Money.ofRupees("200.00")));
        }

        @Test
        void ignoresPeopleWhoAreAlreadySquare() {
            List<Balance> balances = List.of(owes(1, 100), settled(2), settled(3), owed(4, 100));

            assertThat(simplifier.simplify(balances)).containsExactly(
                    new Payment(UserId.of(1), UserId.of(4), Money.ofRupees("100.00")));
        }

        @Test
        void settlesOddAmountsToThePaisa() {
            List<Balance> balances = List.of(
                    Balance.of(UserId.of(1), Money.ofPaise(-3334)),
                    Balance.of(UserId.of(2), Money.ofPaise(-3333)),
                    Balance.of(UserId.of(3), Money.ofPaise(6667)));

            List<Payment> payments = simplifier.simplify(balances);

            assertThat(positionsAfter(balances, payments)).containsExactlyInAnyOrderEntriesOf(
                    Map.of(UserId.of(1), 0L, UserId.of(2), 0L, UserId.of(3), 0L));
        }
    }

    @Nested
    class Guarantees {

        @Test
        void breaksTiesByUserIdSoResultsAreStable() {
            List<Payment> payments = simplifier.simplify(
                    List.of(owes(2, 100), owes(1, 100), owed(3, 200)));

            assertThat(payments).extracting(Payment::from)
                    .containsExactly(UserId.of(1), UserId.of(2));
        }

        @Test
        void producesTheSamePaymentsWhateverOrderBalancesArriveIn() {
            List<Balance> balances = new ArrayList<>(List.of(
                    owes(1, 300), owes(2, 150), owed(3, 200), owed(4, 250)));
            List<Payment> expected = simplifier.simplify(balances);

            for (int seed = 0; seed < 20; seed++) {
                Collections.shuffle(balances, new Random(seed));
                assertThat(simplifier.simplify(balances)).isEqualTo(expected);
            }
        }

        @ParameterizedTest
        @ValueSource(ints = {2, 3, 5, 8, 12, 20})
        void settlesEveryoneInAtMostOneFewerPaymentsThanPeople(int people) {
            Random random = new Random(people * 31L);

            for (int round = 0; round < 50; round++) {
                List<Balance> balances = randomBalancesSummingToZero(people, random);

                List<Payment> payments = simplifier.simplify(balances);

                assertThat(positionsAfter(balances, payments)).allSatisfy(
                        (user, position) -> assertThat(position).as("%s is settled", user).isZero());
                assertThat(payments).hasSizeLessThan(people);
                assertThat(payments).allSatisfy(payment -> {
                    assertThat(payment.amount().isPositive()).isTrue();
                    assertThat(payment.from()).isNotEqualTo(payment.to());
                });
            }
        }

        @Test
        void returnsAnUnmodifiableList() {
            List<Payment> payments = simplifier.simplify(List.of(owes(1, 100), owed(2, 100)));

            assertThatThrownBy(() -> payments.add(
                    new Payment(UserId.of(3), UserId.of(4), Money.ofPaise(1))))
                    .isInstanceOf(UnsupportedOperationException.class);
        }

        private List<Balance> randomBalancesSummingToZero(int people, Random random) {
            List<Balance> balances = new ArrayList<>(people);
            long running = 0;
            for (int user = 1; user < people; user++) {
                long paise = random.nextLong(-500_000, 500_001);
                running += paise;
                balances.add(Balance.of(UserId.of(user), Money.ofPaise(paise)));
            }
            balances.add(Balance.of(UserId.of(people), Money.ofPaise(-running)));
            return balances;
        }
    }

    @Nested
    class Validation {

        @Test
        void rejectsBalancesThatDoNotAddUpToZero() {
            assertThatThrownBy(() -> simplifier.simplify(List.of(owes(1, 500), owed(2, 400))))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("add up to zero")
                    .hasMessageContaining("₹-100.00");
        }

        @Test
        void rejectsTheSameUserTwice() {
            assertThatThrownBy(() -> simplifier.simplify(List.of(owes(1, 500), owed(1, 500))))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("user#1")
                    .hasMessageContaining("twice");
        }

        @Test
        void rejectsMissingBalances() {
            assertThatThrownBy(() -> simplifier.simplify(null))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        void rejectsANullBalance() {
            assertThatThrownBy(() -> simplifier.simplify(Arrays.asList(owes(1, 100), null)))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    @Nested
    class PaymentRules {

        @Test
        void refusesAPaymentToYourself() {
            assertThatThrownBy(() -> new Payment(UserId.of(1), UserId.of(1), Money.ofPaise(100)))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("themselves");
        }

        @Test
        void refusesAZeroOrNegativePayment() {
            assertThatThrownBy(() -> new Payment(UserId.of(1), UserId.of(2), Money.ZERO))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new Payment(UserId.of(1), UserId.of(2), Money.ofPaise(-1)))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void readsAsASentence() {
            assertThat(new Payment(UserId.of(1), UserId.of(2), Money.ofRupees("250.00")))
                    .hasToString("user#1 pays user#2 ₹250.00");
        }
    }
}
