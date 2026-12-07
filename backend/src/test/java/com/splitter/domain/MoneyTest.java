package com.splitter.domain;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyTest {

    private static final Currency INR = Currency.getInstance("INR");
    private static final Currency USD = Currency.getInstance("USD");

    private static Money paise(long amount) {
        return Money.of(amount, INR);
    }

    private static long sum(List<Money> parts) {
        return parts.stream().mapToLong(Money::minorUnits).sum();
    }

    @Nested
    class Creation {

        @Test
        void holdsMinorUnitsAndCurrency() {
            Money money = Money.of(240050, INR);

            assertThat(money.minorUnits()).isEqualTo(240050);
            assertThat(money.currency()).isEqualTo(INR);
        }

        @Test
        void zeroHasNoMinorUnits() {
            assertThat(Money.zero(INR)).isEqualTo(paise(0));
        }

        @ParameterizedTest
        @CsvSource({
                "2400.50, 240050",
                "0.01,         1",
                "0.00,         0",
                "-12.34,   -1234",
                "100,      10000",
        })
        void parsesMajorUnits(String major, long expectedMinorUnits) {
            assertThat(Money.ofMajor(major, INR)).isEqualTo(paise(expectedMinorUnits));
        }

        @Test
        void parsesBigDecimalMajorUnits() {
            assertThat(Money.ofMajor(new BigDecimal("19.99"), INR)).isEqualTo(paise(1999));
        }

        @Test
        void rejectsMorePrecisionThanTheCurrencyHas() {
            assertThatThrownBy(() -> Money.ofMajor("10.005", INR))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("10.005");
        }

        @Test
        void rejectsMissingCurrency() {
            assertThatThrownBy(() -> Money.of(100, null)).isInstanceOf(NullPointerException.class);
        }
    }

    @Nested
    class Arithmetic {

        @Test
        void addsAndSubtracts() {
            assertThat(paise(2500).add(paise(1000))).isEqualTo(paise(3500));
            assertThat(paise(2500).subtract(paise(1000))).isEqualTo(paise(1500));
            assertThat(paise(1000).subtract(paise(2500))).isEqualTo(paise(-1500));
        }

        @Test
        void negatesAndTakesAbsoluteValue() {
            assertThat(paise(2500).negate()).isEqualTo(paise(-2500));
            assertThat(paise(-2500).abs()).isEqualTo(paise(2500));
            assertThat(paise(2500).abs()).isEqualTo(paise(2500));
        }

        @Test
        void refusesToMixCurrencies() {
            Money rupees = paise(100);
            Money dollars = Money.of(100, USD);

            assertThatThrownBy(() -> rupees.add(dollars))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("INR")
                    .hasMessageContaining("USD");
            assertThatThrownBy(() -> rupees.subtract(dollars)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> rupees.compareTo(dollars)).isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void isImmutable() {
            Money original = paise(2500);
            original.add(paise(1000));

            assertThat(original).isEqualTo(paise(2500));
        }
    }

    @Nested
    class Comparison {

        @Test
        void reportsSign() {
            assertThat(paise(0).isZero()).isTrue();
            assertThat(paise(1).isZero()).isFalse();
            assertThat(paise(1).isPositive()).isTrue();
            assertThat(paise(-1).isNegative()).isTrue();
            assertThat(paise(0).isPositive()).isFalse();
            assertThat(paise(0).isNegative()).isFalse();
        }

        @Test
        void ordersByAmount() {
            assertThat(paise(100)).isGreaterThan(paise(99));
            assertThat(paise(-100)).isLessThan(paise(0));
            assertThat(paise(100)).isEqualByComparingTo(paise(100));
        }

        @Test
        void equalsIsValueBased() {
            assertThat(paise(100)).isEqualTo(paise(100)).hasSameHashCodeAs(paise(100));
            assertThat(paise(100)).isNotEqualTo(Money.of(100, USD));
        }
    }

    @Nested
    class Formatting {

        @Test
        void convertsBackToMajorUnits() {
            assertThat(paise(240050).toMajorAmount()).isEqualByComparingTo("2400.50");
            assertThat(paise(-1).toMajorAmount()).isEqualByComparingTo("-0.01");
        }

        @Test
        void printsCurrencyCodeAndAmount() {
            assertThat(paise(240050)).hasToString("INR 2400.50");
        }
    }

    @Nested
    class EvenAllocation {

        @Test
        void splitsEvenlyWhenItDivides() {
            assertThat(paise(90000).allocateEvenly(3))
                    .containsExactly(paise(30000), paise(30000), paise(30000));
        }

        @Test
        void givesLeftoverMinorUnitsToTheEarliestParts() {
            assertThat(paise(10000).allocateEvenly(3))
                    .containsExactly(paise(3334), paise(3333), paise(3333));
        }

        @Test
        void splitsNegativeAmountsWithoutLosingMinorUnits() {
            List<Money> parts = paise(-10000).allocateEvenly(3);

            assertThat(parts).containsExactly(paise(-3333), paise(-3333), paise(-3334));
            assertThat(sum(parts)).isEqualTo(-10000);
        }

        @ParameterizedTest
        @CsvSource({
                "10000, 3", "1, 2", "1, 7", "0, 4", "99999, 7", "7, 7",
                "100, 1", "123457, 11", "-1, 3", "-99999, 7", "999999999, 13",
        })
        void partsAlwaysSumBackToTheTotal(long total, int parts) {
            List<Money> allocated = paise(total).allocateEvenly(parts);

            assertThat(allocated).hasSize(parts);
            assertThat(sum(allocated)).isEqualTo(total);
        }

        @ParameterizedTest
        @ValueSource(ints = {0, -1})
        void rejectsNonPositivePartCounts(int parts) {
            assertThatThrownBy(() -> paise(100).allocateEvenly(parts))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class WeightedAllocation {

        @Test
        void splitsByShares() {
            assertThat(paise(100000).allocate(2, 1, 1))
                    .containsExactly(paise(50000), paise(25000), paise(25000));
        }

        @Test
        void splitsByPercentages() {
            assertThat(paise(240000).allocate(40, 30, 30))
                    .containsExactly(paise(96000), paise(72000), paise(72000));
        }

        @Test
        void splitsByBasisPointsForFractionalPercentages() {
            List<Money> parts = paise(10000).allocate(3333, 3333, 3334);

            assertThat(sum(parts)).isEqualTo(10000);
        }

        @Test
        void givesLeftoverMinorUnitsToTheEarliestPositiveWeights() {
            assertThat(paise(10000).allocate(1, 1, 1))
                    .containsExactly(paise(3334), paise(3333), paise(3333));
        }

        @Test
        void leavesZeroWeightedPartsWithNothing() {
            List<Money> parts = paise(10000).allocate(0, 1, 1, 1);

            assertThat(parts.getFirst()).isEqualTo(paise(0));
            assertThat(parts).containsExactly(paise(0), paise(3334), paise(3333), paise(3333));
        }

        @ParameterizedTest
        @CsvSource({
                "10000, '1,1,1'", "1, '1,2'", "7, '3,3,3'", "0, '5,5'",
                "99999, '1,1,1,1,1,1,1'", "-10000, '1,1,1'", "250000, '7,11,13'",
        })
        void partsAlwaysSumBackToTheTotal(long total, String weightList) {
            long[] weights = java.util.Arrays.stream(weightList.split(",")).mapToLong(Long::parseLong).toArray();

            List<Money> parts = paise(total).allocate(weights);

            assertThat(parts).hasSize(weights.length);
            assertThat(sum(parts)).isEqualTo(total);
        }

        @Test
        void rejectsNoWeights() {
            assertThatThrownBy(() -> paise(100).allocate())
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void rejectsNegativeWeights() {
            assertThatThrownBy(() -> paise(100).allocate(1, -1))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void rejectsWeightsThatAreAllZero() {
            assertThatThrownBy(() -> paise(100).allocate(0, 0))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void keepsTheCurrencyOfTheAllocatedAmount() {
            assertThat(Money.of(100, USD).allocate(1, 1))
                    .allSatisfy(part -> assertThat(part.currency()).isEqualTo(USD));
        }
    }
}
