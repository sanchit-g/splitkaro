package com.splitter.web;

import com.splitter.domain.split.SplitType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;

/**
 * What the feed endpoints return: structured events, not sentences. "Asha added Dinner" is
 * the screen's job, so wording, styling and translation can change without touching the API.
 *
 * <p>People appear as {@code {id, name}} with the name they have <em>now</em>; amounts are
 * strings, as everywhere else.
 *
 * <p>Names here must differ from every other response in the API: OpenAPI knows a type by its
 * simple name, so two called {@code ExpenseResponse} would silently become one.
 */
final class ActivityResponses {

    private ActivityResponses() {
    }

    record UserRef(long id, String name) {
    }

    record ActivityResponse(long id, String type, long groupId, String groupName, UserRef actor, Instant at,
                            DetailsResponse details) {
    }

    /** {@code nextCursor} is null on the last page. */
    record ActivityPageResponse(List<ActivityResponse> items, String nextCursor) {
    }

    /** One shape per activity type; {@code type} on the item says which. */
    @Schema(oneOf = {GroupCreatedResponse.class, GroupRenamedResponse.class, NoDetailsResponse.class,
            MemberRemovedResponse.class, ExpenseEventResponse.class, ExpenseUpdatedResponse.class,
            SettlementEventResponse.class})
    sealed interface DetailsResponse {
    }

    record GroupCreatedResponse(String name) implements DetailsResponse {
    }

    record GroupRenamedResponse(String from, String to) implements DetailsResponse {
    }

    /** Joined and left: the actor is the whole story. */
    record NoDetailsResponse() implements DetailsResponse {
    }

    record MemberRemovedResponse(UserRef member) implements DetailsResponse {
    }

    record ExpenseSummaryResponse(String description, String amount, UserRef paidBy, SplitType splitType) {
    }

    /** Added or deleted. */
    record ExpenseEventResponse(long expenseId, ExpenseSummaryResponse expense) implements DetailsResponse {
    }

    record ExpenseUpdatedResponse(long expenseId, ExpenseSummaryResponse before, ExpenseSummaryResponse after,
                                  boolean sharesChanged) implements DetailsResponse {
    }

    /** Recorded or deleted. */
    record SettlementEventResponse(long settlementId, UserRef from, UserRef to, String amount)
            implements DetailsResponse {
    }
}
