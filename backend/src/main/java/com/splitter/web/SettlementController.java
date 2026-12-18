package com.splitter.web;

import com.splitter.application.Page;
import com.splitter.application.SettlementService;
import com.splitter.application.port.CurrentUser;
import com.splitter.domain.GroupId;
import com.splitter.domain.Money;
import com.splitter.domain.SettlementId;
import com.splitter.domain.UserId;
import com.splitter.domain.settlement.Settlement;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Recording that one member paid another back. Recorded or deleted, never edited. */
@RestController
@RequestMapping("/api/groups/{groupId}/settlements")
class SettlementController {

    private final SettlementService settlements;
    private final CurrentUser currentUser;

    SettlementController(SettlementService settlements, CurrentUser currentUser) {
        this.settlements = settlements;
        this.currentUser = currentUser;
    }

    record RecordSettlementRequest(
            @NotNull @Positive Long fromUserId,
            @NotNull @Positive Long toUserId,
            @NotNull @Pattern(regexp = ExpenseRequests.AMOUNT, message = "must be rupees with at most two decimal places")
            String amount) {
    }

    record SettlementResponse(long id, long groupId, long fromUserId, long toUserId, String amount,
                              long recordedBy, Instant recordedAt) {

        static SettlementResponse of(Settlement settlement) {
            return new SettlementResponse(settlement.id().value(), settlement.group().value(),
                    settlement.payment().from().value(), settlement.payment().to().value(),
                    settlement.payment().amount().toRupees().toPlainString(),
                    settlement.recordedBy().value(), settlement.recordedAt());
        }
    }

    /** {@code nextCursor} is null on the last page. */
    record SettlementPageResponse(List<SettlementResponse> items, String nextCursor) {

        static SettlementPageResponse of(Page<Settlement> page) {
            return new SettlementPageResponse(page.items().stream().map(SettlementResponse::of).toList(),
                    page.next().map(CursorCodec::encode).orElse(null));
        }
    }

    @Operation(summary = "Record a repayment",
            description = "Not capped at what is owed: paying more flips who owes whom.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    SettlementResponse record(@PathVariable long groupId, @Valid @RequestBody RecordSettlementRequest request) {
        return SettlementResponse.of(settlements.record(GroupId.of(groupId), caller(),
                UserId.of(request.fromUserId()), UserId.of(request.toUserId()), Money.ofRupees(request.amount())));
    }

    @Operation(summary = "A page of the group's settlements, newest first")
    @GetMapping
    SettlementPageResponse list(@PathVariable long groupId,
                                @RequestParam(required = false) String after,
                                @RequestParam(defaultValue = "" + ExpenseController.DEFAULT_PAGE_SIZE)
                                @Min(1) @Max(ExpenseController.MAX_PAGE_SIZE) int limit) {
        return SettlementPageResponse.of(settlements.list(GroupId.of(groupId), caller(),
                Optional.ofNullable(after).map(CursorCodec::decode), limit));
    }

    @Operation(summary = "Delete a mistaken settlement", description = "Kept as history; it stops counting.")
    @DeleteMapping("/{settlementId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long groupId, @PathVariable long settlementId) {
        settlements.delete(GroupId.of(groupId), SettlementId.of(settlementId), caller());
    }

    private UserId caller() {
        return currentUser.require().id();
    }
}
