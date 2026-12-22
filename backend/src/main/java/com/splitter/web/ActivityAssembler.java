package com.splitter.web;

import com.splitter.application.ActivityFeed;
import com.splitter.application.port.UserDirectory;
import com.splitter.domain.UserId;
import com.splitter.domain.activity.Activity;
import com.splitter.domain.activity.ActivityDetails;
import com.splitter.domain.activity.ActivityDetails.ExpenseAdded;
import com.splitter.domain.activity.ActivityDetails.ExpenseDeleted;
import com.splitter.domain.activity.ActivityDetails.ExpenseUpdated;
import com.splitter.domain.activity.ActivityDetails.GroupCreated;
import com.splitter.domain.activity.ActivityDetails.GroupRenamed;
import com.splitter.domain.activity.ActivityDetails.MemberJoined;
import com.splitter.domain.activity.ActivityDetails.MemberLeft;
import com.splitter.domain.activity.ActivityDetails.MemberRemoved;
import com.splitter.domain.activity.ActivityDetails.SettlementDeleted;
import com.splitter.domain.activity.ActivityDetails.SettlementRecorded;
import com.splitter.domain.activity.ExpenseSummary;
import com.splitter.domain.group.GroupName;
import com.splitter.domain.settlement.Payment;
import com.splitter.domain.user.User;
import com.splitter.web.ActivityResponses.ActivityPageResponse;
import com.splitter.web.ActivityResponses.ActivityResponse;
import com.splitter.web.ActivityResponses.DetailsResponse;
import com.splitter.web.ActivityResponses.ExpenseEventResponse;
import com.splitter.web.ActivityResponses.ExpenseSummaryResponse;
import com.splitter.web.ActivityResponses.ExpenseUpdatedResponse;
import com.splitter.web.ActivityResponses.GroupCreatedResponse;
import com.splitter.web.ActivityResponses.GroupRenamedResponse;
import com.splitter.web.ActivityResponses.MemberRemovedResponse;
import com.splitter.web.ActivityResponses.NoDetailsResponse;
import com.splitter.web.ActivityResponses.SettlementEventResponse;
import com.splitter.web.ActivityResponses.UserRef;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Turns a feed page into the API shape. Every name on the page is looked up in one query,
 * however many entries mention however many people.
 */
@Component
class ActivityAssembler {

    private final UserDirectory users;

    ActivityAssembler(UserDirectory users) {
        this.users = users;
    }

    ActivityPageResponse toResponse(ActivityFeed feed) {
        Set<UserId> mentioned = new LinkedHashSet<>();
        feed.page().items().forEach(activity -> mentioned.addAll(activity.mentionedUsers()));
        Map<UserId, String> names = users.findAllByIds(mentioned).stream()
                .collect(Collectors.toMap(User::id, user -> user.profile().name()));
        Function<UserId, UserRef> ref = id -> new UserRef(id.value(), names.getOrDefault(id, "Unknown"));

        return new ActivityPageResponse(
                feed.page().items().stream().map(activity -> toItem(activity, feed.groupNames(), ref)).toList(),
                feed.page().next().map(CursorCodec::encode).orElse(null));
    }

    private static ActivityResponse toItem(Activity activity, Map<?, GroupName> groupNames,
                                           Function<UserId, UserRef> ref) {
        GroupName groupName = groupNames.get(activity.group());
        return new ActivityResponse(activity.id().value(), activity.type().name(), activity.group().value(),
                groupName == null ? null : groupName.value(), ref.apply(activity.actor()), activity.at(),
                details(activity.details(), ref));
    }

    private static DetailsResponse details(ActivityDetails details, Function<UserId, UserRef> ref) {
        return switch (details) {
            case GroupCreated created -> new GroupCreatedResponse(created.name().value());
            case GroupRenamed renamed -> new GroupRenamedResponse(renamed.from().value(), renamed.to().value());
            case MemberJoined ignored -> new NoDetailsResponse();
            case MemberLeft ignored -> new NoDetailsResponse();
            case MemberRemoved removed -> new MemberRemovedResponse(ref.apply(removed.member()));
            case ExpenseAdded added -> new ExpenseEventResponse(added.expense().value(), summary(added.summary(), ref));
            case ExpenseUpdated updated -> new ExpenseUpdatedResponse(updated.expense().value(),
                    summary(updated.before(), ref), summary(updated.after(), ref), updated.sharesChanged());
            case ExpenseDeleted deleted ->
                    new ExpenseEventResponse(deleted.expense().value(), summary(deleted.summary(), ref));
            case SettlementRecorded recorded -> settlement(recorded.settlement().value(), recorded.payment(), ref);
            case SettlementDeleted deleted -> settlement(deleted.settlement().value(), deleted.payment(), ref);
        };
    }

    private static ExpenseSummaryResponse summary(ExpenseSummary summary, Function<UserId, UserRef> ref) {
        return new ExpenseSummaryResponse(summary.description().value(),
                summary.amount().toRupees().toPlainString(), ref.apply(summary.paidBy()), summary.splitType());
    }

    private static SettlementEventResponse settlement(long id, Payment payment, Function<UserId, UserRef> ref) {
        return new SettlementEventResponse(id, ref.apply(payment.from()), ref.apply(payment.to()),
                payment.amount().toRupees().toPlainString());
    }
}
