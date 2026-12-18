package com.splitter.web;

import com.splitter.application.ExpensePage;
import com.splitter.domain.Money;
import com.splitter.domain.expense.Expense;
import com.splitter.domain.expense.ExpenseDetails;
import com.splitter.domain.split.SplitType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** What the expense endpoints return. Amounts are strings, for the same reason as in requests. */
final class ExpenseResponses {

    private ExpenseResponses() {
    }

    record ShareResponse(long userId, String value, String amount) {
    }

    record ExpenseResponse(long id, long groupId, String description, String amount, long paidBy,
                           SplitType splitType, List<ShareResponse> shares, long createdBy,
                           Instant createdAt, Instant updatedAt, long version) {

        static ExpenseResponse of(Expense expense) {
            ExpenseDetails details = expense.details();
            List<ShareResponse> shares = new ArrayList<>(details.shares().size());
            for (int i = 0; i < details.shares().size(); i++) {
                BigDecimal value = details.inputs().get(i).value();
                shares.add(new ShareResponse(details.shares().get(i).participant().value(),
                        value == null ? null : value.stripTrailingZeros().toPlainString(),
                        rupees(details.shares().get(i).amount())));
            }
            return new ExpenseResponse(expense.id().value(), expense.group().value(),
                    details.description().value(), rupees(details.amount()), details.paidBy().value(),
                    details.splitType(), shares, expense.createdBy().value(),
                    expense.createdAt(), expense.updatedAt(), expense.version());
        }
    }

    /** {@code nextCursor} is null on the last page. */
    record ExpensePageResponse(List<ExpenseResponse> items, String nextCursor) {

        static ExpensePageResponse of(ExpensePage page) {
            return new ExpensePageResponse(
                    page.items().stream().map(ExpenseResponse::of).toList(),
                    page.next().map(ExpenseCursorCodec::encode).orElse(null));
        }
    }

    private static String rupees(Money money) {
        return money.toRupees().toPlainString();
    }
}
