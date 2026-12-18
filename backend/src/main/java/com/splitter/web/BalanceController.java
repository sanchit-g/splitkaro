package com.splitter.web;

import com.splitter.application.BalanceService;
import com.splitter.application.GroupBalances;
import com.splitter.application.port.CurrentUser;
import com.splitter.domain.GroupId;
import com.splitter.domain.settlement.Balance;
import com.splitter.domain.settlement.Payment;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Who is up, who is down, and how to settle — for one group. */
@RestController
class BalanceController {

    private final BalanceService balances;
    private final CurrentUser currentUser;

    BalanceController(BalanceService balances, CurrentUser currentUser) {
        this.balances = balances;
        this.currentUser = currentUser;
    }

    /** {@code net} is positive when the group owes them. {@code member} is false for someone who has left. */
    record BalanceResponse(long userId, String net, boolean member) {
    }

    record PaymentResponse(long fromUserId, long toUserId, String amount) {

        static PaymentResponse of(Payment payment) {
            return new PaymentResponse(payment.from().value(), payment.to().value(),
                    payment.amount().toRupees().toPlainString());
        }
    }

    record GroupBalancesResponse(List<BalanceResponse> balances, List<PaymentResponse> payments) {

        static GroupBalancesResponse of(GroupBalances result) {
            List<BalanceResponse> balances = result.balances().stream()
                    .map(balance -> toResponse(result, balance))
                    .toList();
            return new GroupBalancesResponse(balances, result.payments().stream().map(PaymentResponse::of).toList());
        }

        private static BalanceResponse toResponse(GroupBalances result, Balance balance) {
            return new BalanceResponse(balance.user().value(), balance.net().toRupees().toPlainString(),
                    result.group().isMember(balance.user()));
        }
    }

    @Operation(summary = "Balances and the settle-up plan",
            description = "Both from one read, so the payments always match the balances. "
                    + "Payments are simplified: the fewest transfers the greedy method finds, at most n−1.")
    @GetMapping("/api/groups/{groupId}/balances")
    GroupBalancesResponse get(@PathVariable long groupId) {
        return GroupBalancesResponse.of(balances.balancesFor(GroupId.of(groupId), currentUser.require().id()));
    }
}
