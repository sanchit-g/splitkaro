package com.splitter.web;

import com.splitter.application.ExpenseService;
import com.splitter.application.port.CurrentUser;
import com.splitter.domain.ExpenseId;
import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import com.splitter.web.ExpenseRequests.CreateExpenseRequest;
import com.splitter.web.ExpenseRequests.ReplaceExpenseRequest;
import com.splitter.web.ExpenseResponses.ExpensePageResponse;
import com.splitter.web.ExpenseResponses.ExpenseResponse;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

/** A group's expenses. Every route answers 404 when the caller is not in the group. */
@RestController
@RequestMapping("/api/groups/{groupId}/expenses")
class ExpenseController {

    static final int DEFAULT_PAGE_SIZE = 20;
    static final int MAX_PAGE_SIZE = 100;

    private final ExpenseService expenses;
    private final CurrentUser currentUser;

    ExpenseController(ExpenseService expenses, CurrentUser currentUser) {
        this.expenses = expenses;
        this.currentUser = currentUser;
    }

    @Operation(summary = "Record an expense",
            description = "Shares are worked out by the server from the split type and participant values.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ExpenseResponse add(@PathVariable long groupId, @Valid @RequestBody CreateExpenseRequest request) {
        return ExpenseResponse.of(expenses.add(GroupId.of(groupId), caller(), request.toCommand()));
    }

    @Operation(summary = "A page of the group's expenses, newest first",
            description = "Pass the previous page's nextCursor as `after` to continue; it is null on the last page.")
    @GetMapping
    ExpensePageResponse list(@PathVariable long groupId,
                             @RequestParam(required = false) String after,
                             @RequestParam(defaultValue = "" + DEFAULT_PAGE_SIZE) @Min(1) @Max(MAX_PAGE_SIZE) int limit) {
        return ExpensePageResponse.of(expenses.list(GroupId.of(groupId), caller(),
                Optional.ofNullable(after).map(ExpenseCursorCodec::decode), limit));
    }

    @Operation(summary = "One expense")
    @GetMapping("/{expenseId}")
    ExpenseResponse get(@PathVariable long groupId, @PathVariable long expenseId) {
        return ExpenseResponse.of(expenses.get(GroupId.of(groupId), ExpenseId.of(expenseId), caller()));
    }

    @Operation(summary = "Replace an expense",
            description = "Send the whole expense and the version you read. Answers 409 if someone else changed it first.")
    @PutMapping("/{expenseId}")
    ExpenseResponse replace(@PathVariable long groupId, @PathVariable long expenseId,
                            @Valid @RequestBody ReplaceExpenseRequest request) {
        return ExpenseResponse.of(expenses.replace(GroupId.of(groupId), ExpenseId.of(expenseId), caller(),
                request.version(), request.toCommand()));
    }

    @Operation(summary = "Delete an expense", description = "Kept as history; it stops counting and showing.")
    @DeleteMapping("/{expenseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long groupId, @PathVariable long expenseId) {
        expenses.delete(GroupId.of(groupId), ExpenseId.of(expenseId), caller());
    }

    private UserId caller() {
        return currentUser.require().id();
    }
}
