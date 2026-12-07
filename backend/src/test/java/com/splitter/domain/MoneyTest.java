package com.splitter.domain;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static com.splitter.domain.Money.ofPaise;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyTest {

    private static long sum(List<Money> parts) {
        return parts.stream().mapToLong(Money::paise).sum();
    }

    @Nested
    class Creation {

        @Test
        void holdsPaise() {
            assertThat(ofPaise(240050).paise()).isEqualTo(240050);
        }

        @Test
        void zeroHasNoPaise() {
            assertThat(Money.ZERO).isEqualTo(ofPaise(0));
        }

        @ParameterizedTest
        @CsvSource({
                "2400.50, 240050",
                "0.01,         1",
                "0.00,         0",
                "-12.34,   -1234",
                "100,      10000",
        })
        void parsesRupees(String rupees, long expectedPaise) {
            assertThat(Money.ofRupees(rupees)).isEqualTo(ofPaise(expectedPaise));
        }

        @Test
        void parsesBigDecimalRupees() {
            assertThat(Money.ofRupees(new BigDecimal("19.99"))).isEqualTo(ofPaise(1999));
        }

        @Test
        void rejectsFractionsOfAPaisa() {
            assertThatThrownBy(() -> Money.ofRupees("10.005"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("10.005");
        }

        @Test
        void rejectsTextThatIsNotAnAmount() {
            assertThatThrownBy(() -> Money.ofRupees("twelve"))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class Arithmetic {

        @Test
        void addsAndSubtracts() {
            assertThat(ofPaise(2500).add(ofPaise(1000))).isEqualTo(ofPaise(3500));
            assertThat(ofPaise(2500).subtract(ofPaise(1000))).isEqualTo(ofPaise(1500));
            assertThat(ofPaise(1000).subtract(ofPaise(2500))).isEqualTo(ofPaise(-1500));
        }

        @Test
        void negatesAndTakesAbsoluteValue() {
            assertThat(ofPaise(2500).negate()).isEqualTo(ofPaise(-2500));
            assertThat(ofPaise(-2500).abs()).isEqualTo(ofPaise(2500));
            assertThat(ofPaise(2500).abs()).isEqualTo(ofPaise(2500));
        }

        @Test
        void failsLoudlyOnOverflow() {
            assertThatThrownBy(() -> ofPaise(Long.MAX_VALUE).add(ofPaise(1)))
                    .isInstanceOf(ArithmeticException.class);
        }

        @Test
        void isImmutable() {
            Money original = ofPaise(2500);
            original.add(ofPaise(1000));

            assertThat(original).isEqualTo(ofPaise(2500));
        }
    }

    @Nested
    class Comparison {

        @Test
        void reportsSign() {
            assertThat(ofPaise(0).isZero()).isTrue();
            assertThat(ofPaise(1).isZero()).isFalse();
            assertThat(ofPaise(1).isPositive()).isTrue();
            assertThat(ofPaise(-1).isNegative()).isTrue();
            assertThat(ofPaise(0).isPositive()).isFalse();
            assertThat(ofPaise(0).isNegative()).isFalse();
        }

        @Test
        void ordersByAmount() {
            assertThat(ofPaise(100)).isGreaterThan(ofPaise(99));
            assertThat(ofPaise(-100)).isLessThan(Money.ZERO);
            assertThat(ofPaise(100)).isEqualByComparingTo(ofPaise(100));
        }

        @Test
        void equalsIsValueBased() {
            assertThat(ofPaise(100)).isEqualTo(ofPaise(100)).hasSameHashCodeAs(ofPaise(100));
            assertThat(ofPaise(100)).isNotEqualTo(ofPaise(101));
        }
    }

    @Nested
    class Formatting {

        @Test
        void convertsBackToRupees() {
            assertThat(ofPaise(240050).toRupees()).isEqualByComparingTo("2400.50");
            assertThat(ofPaise(-1).toRupees()).isEqualByComparingTo("-0.01");
        }

        @Test
        void printsRupeesForLogs() {
            assertThat(ofPaise(240050)).hasToString("₹2400.50");
            assertThat(ofPaise(-1234)).hasToString("₹-12.34");
        }

        @Test
        void roundTripsThroughRupees() {
            assertThat(Money.ofRupees(ofPaise(240050).toRupees())).isEqualTo(ofPaise(240050));
        }
    }

    @Nested
    class EvenAllocation {

        @Test
        void splitsEvenlyWhenItDivides() {
            assertThat(ofPaise(90000).allocateEvenly(3))
                    .containsExactly(ofPaise(30000), ofPaise(30000), ofPaise(30000));
        }

        @Test
        void givesLeftoverPaiseToTheEarliestParts() {
            assertThat(ofPaise(10000).allocateEvenly(3))
                    .containsExactly(ofPaise(3334), ofPaise(3333), ofPaise(3333));
        }

        @Test
        void splitsNegativeAmountsWithoutLosingPaise() {
            List<Money> parts = ofPaise(-10000).allocateEvenly(3);

            assertThat(parts).containsExactly(ofPaise(-3333), ofPaise(-3333), ofPaise(-3334));
            assertThat(sum(parts)).isEqualTo(-10000);
        }

        @ParameterizedTest
        @CsvSource({
                "10000, 3", "1, 2", "1, 7", "0, 4", "99999, 7", "7, 7",
                "100, 1", "123457, 11", "-1, 3", "-99999, 7", "999999999, 13",
        })
        void partsAlwaysSumBackToTheTotal(long total, int parts) {
            List<Money> allocated = ofPaise(total).allocateEvenly(parts);

            assertThat(allocated).hasSize(parts);
            assertThat(sum(allocated)).isEqualTo(total);
        }

        @ParameterizedTest
        @ValueSource(ints = {0, -1})
        void rejectsNonPositivePartCounts(int parts) {
            assertThatThrownBy(() -> ofPaise(100).allocateEvenly(parts))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class WeightedAllocation {

        @Test
        void splitsByShares() {
            assertThat(ofPaise(100000).allocate(2, 1, 1))
                    .containsExactly(ofPaise(50000), ofPaise(25000), ofPaise(25000));
        }

        @Test
        void splitsByPercentages() {
            assertThat(ofPaise(240000).allocate(40, 30, 30))
                    .containsExactly(ofPaise(96000), ofPaise(72000), ofPaise(72000));
        }

        @Test
        void splitsByBasisPointsForFractionalPercentages() {
            assertThat(sum(ofPaise(10000).allocate(3333, 3333, 3334))).isEqualTo(10000);
        }

        @Test
        void givesLeftoverPaiseToTheEarliestPositiveWeights() {
            assertThat(ofPaise(10000).allocate(1, 1, 1))
                    .containsExactly(ofPaise(3334), ofPaise(3333), ofPaise(3333));
        }

        @Test
        void leavesZeroWeightedPartsWithNothing() {
            assertThat(ofPaise(10000).allocate(0, 1, 1, 1))
                    .containsExactly(Money.ZERO, ofPaise(3334), ofPaise(3333), ofPaise(3333));
        }

        @ParameterizedTest
        @CsvSource({
                "10000, '1,1,1'", "1, '1,2'", "7, '3,3,3'", "0, '5,5'",
                "99999, '1,1,1,1,1,1,1'", "-10000, '1,1,1'", "250000, '7,11,13'",
        })
        void partsAlwaysSumBackToTheTotal(long total, String weightList) {
            long[] weights = Arrays.stream(weightList.split(",")).mapToLong(Long::parseLong).toArray();

            List<Money> parts = ofPaise(total).allocate(weights);

            assertThat(parts).hasSize(weights.length);
            assertThat(sum(parts)).isEqualTo(total);
        }

        @Test
        void rejectsNoWeights() {
            assertThatThrownBy(() -> ofPaise(100).allocate())
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void rejectsNegativeWeights() {
            assertThatThrownBy(() -> ofPaise(100).allocate(1, -1))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void rejectsWeightsThatAreAllZero() {
            assertThatThrownBy(() -> ofPaise(100).allocate(0, 0))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
