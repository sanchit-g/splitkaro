package com.splitter.domain.settlement;

import com.splitter.domain.GroupId;
import com.splitter.domain.Money;
import com.splitter.domain.SettlementId;
import com.splitter.domain.UserId;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SettlementTest {

    @Test
    void wrapsAPaymentThatHappened() {
        Payment payment = new Payment(UserId.of(2), UserId.of(1), Money.ofRupees("100"));
        Settlement settlement = new Settlement(SettlementId.of(5), GroupId.of(3), payment, UserId.of(2),
                Instant.parse("2026-03-01T10:00:00Z"));

        assertThat(settlement.payment().from()).isEqualTo(UserId.of(2));
        assertThat(settlement.id()).hasToString("settlement#5");
    }

    @Test
    void cannotSettleWithYourself() {
        // Enforced by Payment, which a settlement is built from.
        assertThatThrownBy(() -> new Payment(UserId.of(1), UserId.of(1), Money.ofRupees("1")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void idMustBePositive() {
        assertThatThrownBy(() -> SettlementId.of(0)).isInstanceOf(IllegalArgumentException.class);
    }
}
