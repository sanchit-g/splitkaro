package com.splitter.web;

import com.splitter.application.ExpenseCommand;
import com.splitter.domain.Money;
import com.splitter.domain.UserId;
import com.splitter.domain.expense.Description;
import com.splitter.domain.split.SplitInput;
import com.splitter.domain.split.SplitType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/**
 * What a client sends to record or replace an expense.
 *
 * <p>Amounts and values are JSON strings, not numbers. A JSON number becomes an IEEE double
 * in JavaScript, which cannot hold 0.1 exactly; a string reaches {@link Money} untouched.
 * The size limits keep every value inside what the database column holds exactly.
 */
final class ExpenseRequests {

    /** Up to ten billion rupees, at most two decimal places. */
    static final String AMOUNT = "^\\d{1,10}(\\.\\d{1,2})?$";
    /** A percentage, exact amount or weight: non-negative, at most two decimal places. */
    static final String VALUE = "^\\d{1,12}(\\.\\d{1,2})?$";
    static final int MAX_PARTICIPANTS = 100;

    private ExpenseRequests() {
    }

    /** The fields both requests share, so they convert to a command in one place. */
    interface ExpenseFields {
        String description();

        String amount();

        Long paidBy();

        SplitType splitType();

        List<ParticipantRequest> participants();

        default ExpenseCommand toCommand() {
            List<SplitInput> inputs = participants().stream()
                    .map(p -> new SplitInput(UserId.of(p.userId()), p.value() == null ? null : new BigDecimal(p.value())))
                    .toList();
            return new ExpenseCommand(Description.of(description()), Money.ofRupees(amount()),
                    UserId.of(paidBy()), splitType(), inputs);
        }
    }

    record ParticipantRequest(
            @NotNull @Positive Long userId,
            @Pattern(regexp = VALUE, message = "must be a non-negative number with at most two decimal places")
            String value) {
    }

    record CreateExpenseRequest(
            @NotBlank @Size(max = Description.MAX_LENGTH) String description,
            @NotNull @Pattern(regexp = AMOUNT, message = "must be rupees with at most two decimal places")
            String amount,
            @NotNull @Positive Long paidBy,
            @NotNull SplitType splitType,
            @NotEmpty @Size(max = MAX_PARTICIPANTS) List<@NotNull @Valid ParticipantRequest> participants)
            implements ExpenseFields {
    }

    /** The whole expense again, plus the version the client read it at. */
    record ReplaceExpenseRequest(
            @NotNull @PositiveOrZero Long version,
            @NotBlank @Size(max = Description.MAX_LENGTH) String description,
            @NotNull @Pattern(regexp = AMOUNT, message = "must be rupees with at most two decimal places")
            String amount,
            @NotNull @Positive Long paidBy,
            @NotNull SplitType splitType,
            @NotEmpty @Size(max = MAX_PARTICIPANTS) List<@NotNull @Valid ParticipantRequest> participants)
            implements ExpenseFields {
    }
}
