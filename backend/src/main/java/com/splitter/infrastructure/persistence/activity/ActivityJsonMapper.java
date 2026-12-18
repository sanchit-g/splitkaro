package com.splitter.infrastructure.persistence.activity;

import com.splitter.domain.ExpenseId;
import com.splitter.domain.Money;
import com.splitter.domain.SettlementId;
import com.splitter.domain.UserId;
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
import com.splitter.domain.activity.ActivityType;
import com.splitter.domain.activity.ExpenseSummary;
import com.splitter.domain.expense.Description;
import com.splitter.domain.group.GroupName;
import com.splitter.domain.settlement.Payment;
import com.splitter.domain.split.SplitType;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Turns {@link ActivityDetails} into the stored row and back. The only place that knows the
 * storage format, and the only place in the feed that touches Jackson.
 *
 * <p>Field names are written out by hand rather than derived from the records, so renaming
 * a Java field cannot silently change what is on disk and orphan years of rows. It uses its
 * own {@link JsonMapper} for the same reason: how the API happens to format JSON must never
 * change how history is stored.
 *
 * <p>Both directions are exhaustive switches (over the sealed interface, then over the
 * enum), so a new activity type does not compile until it can be stored and read back.
 */
final class ActivityJsonMapper {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private ActivityJsonMapper() {
    }

    /** The parts of a row that depend on the type. */
    record Stored(String type, Long subjectId, String details) {
    }

    static Stored toStored(ActivityDetails details) {
        ObjectNode node = JSON.createObjectNode();
        Long subject = switch (details) {
            case GroupCreated created -> {
                node.put("name", created.name().value());
                yield null;
            }
            case GroupRenamed renamed -> {
                node.put("from", renamed.from().value());
                node.put("to", renamed.to().value());
                yield null;
            }
            case MemberJoined ignored -> null;
            case MemberLeft ignored -> null;
            case MemberRemoved removed -> removed.member().value();
            case ExpenseAdded added -> {
                writeSummary(node, added.summary());
                yield added.expense().value();
            }
            case ExpenseUpdated updated -> {
                writeSummary(node.putObject("before"), updated.before());
                writeSummary(node.putObject("after"), updated.after());
                node.put("sharesChanged", updated.sharesChanged());
                yield updated.expense().value();
            }
            case ExpenseDeleted deleted -> {
                writeSummary(node, deleted.summary());
                yield deleted.expense().value();
            }
            case SettlementRecorded recorded -> {
                writePayment(node, recorded.payment());
                yield recorded.settlement().value();
            }
            case SettlementDeleted deleted -> {
                writePayment(node, deleted.payment());
                yield deleted.settlement().value();
            }
        };
        return new Stored(details.type().name(), subject, JSON.writeValueAsString(node));
    }

    static ActivityDetails fromStored(String type, Long subjectId, String details) {
        JsonNode node = JSON.readTree(details);
        return switch (ActivityType.valueOf(type)) {
            case GROUP_CREATED -> new GroupCreated(GroupName.of(text(node, "name")));
            case GROUP_RENAMED -> new GroupRenamed(GroupName.of(text(node, "from")), GroupName.of(text(node, "to")));
            case MEMBER_JOINED -> new MemberJoined();
            case MEMBER_LEFT -> new MemberLeft();
            case MEMBER_REMOVED -> new MemberRemoved(UserId.of(subjectId));
            case EXPENSE_ADDED -> new ExpenseAdded(ExpenseId.of(subjectId), readSummary(node));
            case EXPENSE_UPDATED -> new ExpenseUpdated(ExpenseId.of(subjectId),
                    readSummary(node.required("before")), readSummary(node.required("after")),
                    node.required("sharesChanged").asBoolean());
            case EXPENSE_DELETED -> new ExpenseDeleted(ExpenseId.of(subjectId), readSummary(node));
            case SETTLEMENT_RECORDED -> new SettlementRecorded(SettlementId.of(subjectId), readPayment(node));
            case SETTLEMENT_DELETED -> new SettlementDeleted(SettlementId.of(subjectId), readPayment(node));
        };
    }

    private static void writeSummary(ObjectNode node, ExpenseSummary summary) {
        node.put("description", summary.description().value());
        node.put("amountPaise", summary.amount().paise());
        node.put("paidBy", summary.paidBy().value());
        node.put("splitType", summary.splitType().name());
    }

    private static ExpenseSummary readSummary(JsonNode node) {
        return new ExpenseSummary(Description.of(text(node, "description")),
                Money.ofPaise(node.required("amountPaise").asLong()),
                UserId.of(node.required("paidBy").asLong()),
                SplitType.valueOf(text(node, "splitType")));
    }

    private static void writePayment(ObjectNode node, Payment payment) {
        node.put("from", payment.from().value());
        node.put("to", payment.to().value());
        node.put("amountPaise", payment.amount().paise());
    }

    private static Payment readPayment(JsonNode node) {
        return new Payment(UserId.of(node.required("from").asLong()), UserId.of(node.required("to").asLong()),
                Money.ofPaise(node.required("amountPaise").asLong()));
    }

    private static String text(JsonNode node, String field) {
        return node.required(field).asString();
    }
}
